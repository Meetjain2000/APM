import argparse
import json
import os
import time
from collections import deque, defaultdict
from dataclasses import dataclass
from typing import Optional, List, Dict

import numpy as np
import pandas as pd
import streamlit as st

try:
    from openai import OpenAI
    HAS_OPENAI = True
except ImportError:
    HAS_OPENAI = False

try:
    from dotenv import load_dotenv
    load_dotenv()  # Load .env file
    HAS_DOTENV = True
except ImportError:
    HAS_DOTENV = False

try:
    import plotly.graph_objects as go
    from plotly.subplots import make_subplots
    HAS_PLOTLY = True
except ImportError:
    HAS_PLOTLY = False
    import matplotlib.pyplot as plt
    import matplotlib.dates as mdates


PREFIX = "APM_RECORD "


def parse_args():
	parser = argparse.ArgumentParser()
	parser.add_argument("--log", default=os.environ.get("APM_LOG", "C:/temp/apm.jsonl"))
	import sys
	if "--" in sys.argv:
		idx = sys.argv.index("--")
		return parser.parse_args(sys.argv[idx+1:])
	return parser.parse_args([])


@dataclass
class Record:
	callId: int
	parentId: int
	fn: str
	ts: int
	durMs: int
	exc: bool
	depth: int
	threadId: Optional[int] = None
	thread: Optional[str] = None
	excType: Optional[str] = None
	excMsg: Optional[str] = None

	@staticmethod
	def from_json(line: str) -> Optional["Record"]:
		if not line.startswith(PREFIX):
			return None
		try:
			obj = json.loads(line[len(PREFIX):])
			return Record(
				callId=int(obj.get("callId", -1)),
				parentId=int(obj.get("parentId", -1)),
				fn=str(obj.get("fn", "")),
				ts=int(obj.get("ts", int(time.time() * 1000))),
				durMs=int(obj.get("durMs", 0)),
				exc=bool(obj.get("exc", False)),
				depth=int(obj.get("depth", 0)),
				threadId=int(obj.get("threadId", -1)) if obj.get("threadId") is not None else None,
				thread=obj.get("thread"),
				excType=obj.get("excType"),
				excMsg=obj.get("excMsg"),
			)
		except Exception:
			return None


class Tailer:
	def __init__(self, path: str, max_rows: int = 200000):
		self.path = path
		self.max_rows = max_rows
		self.buffer: deque[Record] = deque(maxlen=max_rows)
		self.file = None
		self._open()

	def _open(self):
		self.file = open(self.path, "r", encoding="utf-8", errors="ignore")
		self.file.seek(0, os.SEEK_END)

	def poll(self, max_read: int = 1000) -> int:
		count = 0
		for _ in range(max_read):
			pos = self.file.tell()
			line = self.file.readline()
			if not line:
				self.file.seek(pos)
				break
			rec = Record.from_json(line.strip())
			if rec:
				self.buffer.append(rec)
				count += 1
		return count

	def to_dataframe(self) -> pd.DataFrame:
		if not self.buffer:
			return pd.DataFrame(columns=["ts", "fn", "durMs", "exc", "depth", "callId", "parentId", "thread", "threadId", "excType", "excMsg"])
		rows = [r.__dict__ for r in self.buffer]
		df = pd.DataFrame(rows)
		df["ts"] = pd.to_datetime(df["ts"], unit="ms")
		return df


def compute_kpis(df: pd.DataFrame) -> Dict[str, Optional[float]]:
	if df.empty:
		return {"calls": 0, "errors": 0, "errRate": 0.0, "avg": None, "p50": None, "p95": None, "p99": None, "mx": None, "anomalies": 0}
	calls = len(df)
	errors = int(df["exc"].sum())
	dur = df["durMs"].astype(float)
	avg = float(dur.mean()) if calls else None
	p50 = float(np.percentile(dur, 50)) if calls else None
	p95 = float(np.percentile(dur, 95)) if calls else None
	p99 = float(np.percentile(dur, 99)) if calls else None
	mx = float(dur.max()) if calls else None
	return {
		"calls": calls, "errors": errors, "errRate": (errors / calls) if calls else 0.0,
		"avg": avg, "p50": p50, "p95": p95, "p99": p99, "mx": mx, "anomalies": 0
	}


def leaderboard(df: pd.DataFrame, limit: int = 20) -> pd.DataFrame:
	if df.empty:
		return df
	g = df.groupby("fn").agg(
		calls=("durMs", "count"),
		avg=("durMs", "mean"),
		p50=("durMs", lambda s: np.percentile(s, 50)),
		p95=("durMs", lambda s: np.percentile(s, 95)),
		p99=("durMs", lambda s: np.percentile(s, 99)),
		mx=("durMs", "max"),
		errors=("exc", "sum"),
		errorRate=("exc", lambda s: s.mean() * 100)
	)
	g = g.sort_values("p95", ascending=False).head(limit)
	return g.reset_index()


def detect_anomalies_zscore(df: pd.DataFrame, fn: str, window: int, z_thresh: float) -> pd.DataFrame:
	"""Z-score based anomaly detection"""
	cdf = df[df["fn"] == fn].sort_values("ts").copy()
	if cdf.empty or len(cdf) < 5:
		return cdf
	dur = cdf["durMs"].astype(float)
	roll_mean = dur.rolling(window=window, min_periods=max(5, window // 3)).mean()
	roll_std = dur.rolling(window=window, min_periods=max(5, window // 3)).std(ddof=0)
	z = (dur - roll_mean) / (roll_std.replace(0, np.nan))
	cdf["anomaly_zscore"] = z.abs() >= z_thresh
	cdf["zscore"] = z
	cdf["mean"] = roll_mean
	cdf["std"] = roll_std
	return cdf


def detect_anomalies_percentile(df: pd.DataFrame, fn: str, percentile: float = 95) -> pd.DataFrame:
	"""Percentile-based anomaly detection"""
	cdf = df[df["fn"] == fn].sort_values("ts").copy()
	if cdf.empty:
		return cdf
	dur = cdf["durMs"].astype(float)
	threshold = np.percentile(dur, percentile)
	cdf["anomaly_percentile"] = dur > threshold
	cdf["percentile_threshold"] = threshold
	return cdf


def detect_anomalies_iqr(df: pd.DataFrame, fn: str, multiplier: float = 1.5) -> pd.DataFrame:
	"""IQR (Interquartile Range) based anomaly detection"""
	cdf = df[df["fn"] == fn].sort_values("ts").copy()
	if cdf.empty:
		return cdf
	dur = cdf["durMs"].astype(float)
	Q1 = dur.quantile(0.25)
	Q3 = dur.quantile(0.75)
	IQR = Q3 - Q1
	lower_bound = Q1 - multiplier * IQR
	upper_bound = Q3 + multiplier * IQR
	cdf["anomaly_iqr"] = (dur < lower_bound) | (dur > upper_bound)
	cdf["iqr_lower"] = lower_bound
	cdf["iqr_upper"] = upper_bound
	return cdf


def detect_anomalies_mad(df: pd.DataFrame, fn: str, threshold: float = 3.0) -> pd.DataFrame:
	"""MAD (Median Absolute Deviation) based anomaly detection"""
	cdf = df[df["fn"] == fn].sort_values("ts").copy()
	if cdf.empty:
		return cdf
	dur = cdf["durMs"].astype(float)
	median = dur.median()
	mad = (dur - median).abs().median()
	if mad == 0:
		mad = dur.std()  # Fallback to std if MAD is 0
	modified_z = 0.6745 * (dur - median) / mad  # 0.6745 makes it comparable to z-score
	cdf["anomaly_mad"] = modified_z.abs() >= threshold
	cdf["mad_score"] = modified_z
	return cdf


def classify_anomaly_type(anomaly_row: pd.Series, historical: pd.DataFrame, fn: str) -> str:
	"""Classify the type of anomaly based on patterns"""
	if historical.empty or len(historical) < 5:
		return "Unknown"
	
	dur = anomaly_row["durMs"]
	has_error = anomaly_row.get("exc", False)
	historical_dur = historical[historical["fn"] == fn]["durMs"]
	
	if has_error:
		return "Error Anomaly"
	
	# Calculate percentiles
	p50 = historical_dur.quantile(0.5)
	p95 = historical_dur.quantile(0.95)
	p99 = historical_dur.quantile(0.99)
	mean = historical_dur.mean()
	
	# Spike: sudden large increase
	if dur > p99 * 1.5:
		return "Performance Spike"
	
	# Degradation: gradual increase over time
	if dur > p95 * 1.2:
		# Check if recent trend is increasing
		recent = historical.tail(10)
		if len(recent) > 3:
			trend = recent["durMs"].diff().mean()
			if trend > 0:
				return "Performance Degradation"
		return "High Latency"
	
	# Low latency anomaly (unusually fast - could indicate caching or optimization)
	if dur < p50 * 0.5:
		return "Unusually Fast"
	
	# Error pattern
	if has_error:
		return "Error Pattern"
	
	return "Latency Anomaly"


def analyze_anomalies_with_ai(anomalies_df: pd.DataFrame, api_key: str, model: str = "gpt-4o-mini") -> Dict:
	"""Send anomalies to OpenAI for analysis"""
	if not HAS_OPENAI:
		return {"error": "OpenAI package not installed"}
	
	if anomalies_df.empty:
		return {"error": "No anomalies to analyze"}
	
	try:
		client = OpenAI(api_key=api_key, timeout=30.0)
		
		# Prepare summary data
		summary = {
			"total_anomalies": len(anomalies_df),
			"functions_affected": anomalies_df["fn"].nunique(),
			"anomaly_types": anomalies_df.get("anomaly_type", "Unknown").value_counts().to_dict() if "anomaly_type" in anomalies_df.columns else {},
			"avg_duration": float(anomalies_df["durMs"].mean()),
			"max_duration": float(anomalies_df["durMs"].max()),
			"error_count": int(anomalies_df["exc"].sum()) if "exc" in anomalies_df.columns else 0,
			"time_range": {
				"start": str(anomalies_df["ts"].min()),
				"end": str(anomalies_df["ts"].max())
			}
		}
		
		# Get top anomalies for detailed analysis
		top_anomalies = anomalies_df.nlargest(10, "durMs")[["fn", "durMs", "exc", "excType", "ts", "anomaly_type"]].to_dict("records")
		
		# Prepare prompt
		prompt = f"""You are an APM (Application Performance Monitoring) expert analyzing performance anomalies.

Summary:
- Total anomalies detected: {summary['total_anomalies']}
- Functions affected: {summary['functions_affected']}
- Average duration: {summary['avg_duration']:.2f}ms
- Max duration: {summary['max_duration']:.2f}ms
- Errors: {summary['error_count']}
- Time range: {summary['time_range']['start']} to {summary['time_range']['end']}

Top Anomalies:
{json.dumps(top_anomalies, indent=2, default=str)}

Please provide:
1. Root cause analysis - What likely caused these anomalies?
2. Severity assessment - How critical are these issues? (Low/Medium/High/Critical)
3. Recommendations - What actions should be taken?
4. Patterns detected - Any recurring patterns or trends?
5. Risk assessment - Potential impact on the application

Format your response as JSON with keys: root_cause, severity, recommendations (array), patterns, risk_assessment.
"""
		
		response = client.chat.completions.create(
			model=model,
			messages=[
				{"role": "system", "content": "You are an expert APM analyst. Provide concise, actionable insights in JSON format."},
				{"role": "user", "content": prompt}
			],
			temperature=0.3,
			max_tokens=1000,
			timeout=30.0
		)
		
		content = response.choices[0].message.content
		
		# Try to parse JSON from response
		try:
			# Extract JSON if wrapped in markdown
			if "```json" in content:
				content = content.split("```json")[1].split("```")[0].strip()
			elif "```" in content:
				content = content.split("```")[1].split("```")[0].strip()
			
			analysis = json.loads(content)
			analysis["raw_response"] = response.choices[0].message.content
			return analysis
		except json.JSONDecodeError:
			# If not JSON, return as text
			return {
				"analysis": content,
				"raw_response": content
			}
			
	except Exception as e:
		error_msg = str(e)
		# Provide more helpful error messages
		if "Connection" in error_msg or "timeout" in error_msg.lower() or "network" in error_msg.lower():
			return {"error": f"Connection error: Unable to reach OpenAI API. Please check your internet connection and try again. Details: {error_msg}"}
		elif "401" in error_msg or "Unauthorized" in error_msg or "Invalid API key" in error_msg:
			return {"error": f"Authentication error: Invalid API key. Please check your OPENAI_API_KEY in .env file. Details: {error_msg}"}
		elif "429" in error_msg or "rate limit" in error_msg.lower():
			return {"error": f"Rate limit exceeded: Too many requests. Please wait a moment and try again. Details: {error_msg}"}
		else:
			return {"error": f"Error calling OpenAI API: {error_msg}"}


def aggregate_data(df: pd.DataFrame, interval_seconds: int = 5) -> pd.DataFrame:
	"""Aggregate data by time intervals to reduce data points"""
	if df.empty:
		return df
	df = df.copy()
	df["time_bucket"] = df["ts"].dt.floor(f"{interval_seconds}s")
	agg = df.groupby(["time_bucket", "fn"]).agg({
		"durMs": ["mean", "max", "min", "count"],
		"exc": "sum"
	}).reset_index()
	agg.columns = ["ts", "fn", "durMs_mean", "durMs_max", "durMs_min", "count", "errors"]
	agg["durMs"] = agg["durMs_mean"]  # Use mean for visualization
	return agg.sort_values("ts")


def build_trace(df: pd.DataFrame, root_max: int = 200) -> Dict[int, List[int]]:
	graph: Dict[int, List[int]] = defaultdict(list)
	for _, row in df.iterrows():
		pid = int(row["parentId"]) if pd.notna(row["parentId"]) else -1
		cid = int(row["callId"]) if pd.notna(row["callId"]) else -1
		graph[pid].append(cid)
	return graph


def main():
	args = parse_args()
	st.set_page_config(page_title="APM Anomaly Dashboard", layout="wide", initial_sidebar_state="expanded")
	
	# Custom CSS for better UI
	st.markdown("""
		<style>
		.metric-card {
			background-color: #f0f2f6;
			padding: 1rem;
			border-radius: 0.5rem;
			border-left: 4px solid #1f77b4;
		}
		.anomaly-high {
			background-color: #ffebee;
			padding: 0.5rem;
			border-radius: 0.25rem;
		}
		</style>
	""", unsafe_allow_html=True)
	
	st.title("🚀 APM Anomaly Dashboard")
	st.markdown("Real-time application performance monitoring with advanced anomaly detection")

	# Sidebar controls
	with st.sidebar:
		st.header("⚙️ Configuration")
		log_path = st.text_input("Log file", value=args.log)
		refresh_sec = st.slider("Refresh rate (sec)", 0.5, 5.0, 2.0, 0.5)
		
		st.divider()
		st.subheader("📊 Data Settings")
		max_rows = st.number_input("Max rows in memory", 10000, 1000000, 100000, 10000)
		aggregate = st.checkbox("Aggregate data for charts", value=True, help="Reduces data points for better visualization")
		agg_interval = st.slider("Aggregation interval (sec)", 1, 60, 5, 1) if aggregate else 5
		
		st.divider()
		st.subheader("🔍 Anomaly Detection")
		anomaly_method = st.selectbox(
			"Detection Method",
			["Z-Score", "Percentile", "IQR", "MAD", "All Methods"],
			index=0,
			help="Choose anomaly detection algorithm"
		)
		
		if anomaly_method in ["Z-Score", "All Methods"]:
			win = st.slider("Rolling window", 10, 500, 50, 10)
			z_thresh = st.slider("Z-score threshold", 1.0, 6.0, 2.5, 0.5)
		
		if anomaly_method in ["Percentile", "All Methods"]:
			percentile_thresh = st.slider("Percentile threshold", 90.0, 99.9, 95.0, 0.5)
		
		if anomaly_method in ["IQR", "All Methods"]:
			iqr_mult = st.slider("IQR multiplier", 1.0, 3.0, 1.5, 0.1)
		
		if anomaly_method in ["MAD", "All Methods"]:
			mad_thresh = st.slider("MAD threshold", 1.0, 5.0, 3.0, 0.5)
		
		st.divider()
		st.caption("💡 Start your Java app with the APM agent writing to the log file above.")

	if not os.path.exists(log_path):
		st.warning(f"⚠️ Log file not found: {log_path}")
		st.info("Waiting for log file to be created...")
		time.sleep(refresh_sec)
		st.rerun()

	if "tailer" not in st.session_state or st.session_state["tailer"].path != log_path:
		st.session_state["tailer"] = Tailer(log_path, max_rows=max_rows)
	
	tailer: Tailer = st.session_state["tailer"]
	read = tailer.poll(20000)
	df = tailer.to_dataframe()

	# KPIs
	k = compute_kpis(df)
	
	st.markdown("### 📈 System Overview")
	col1, col2, col3, col4, col5, col6 = st.columns(6)
	with col1:
		st.metric("Total Calls", f"{k['calls']:,}", delta=f"+{read}" if read > 0 else None)
	with col2:
		st.metric("Errors", k["errors"], delta=f"{k['errRate']*100:.2f}%", delta_color="inverse" if k['errRate'] > 0 else "normal")
	with col3:
		st.metric("Avg Latency", f"{k['avg']:.0f}ms" if k["avg"] else "-")
	with col4:
		st.metric("P95 Latency", f"{k['p95']:.0f}ms" if k["p95"] else "-")
	with col5:
		st.metric("P99 Latency", f"{k['p99']:.0f}ms" if k["p99"] else "-")
	with col6:
		st.metric("Max Latency", f"{k['mx']:.0f}ms" if k["mx"] else "-")
	
	st.caption(f"📥 Read {read} new records | 💾 {len(df):,} rows in memory | ⏱️ Last update: {pd.Timestamp.now().strftime('%H:%M:%S')}")

	# Tabs for different views
	tab1, tab2, tab3, tab4, tab5 = st.tabs(["📊 Performance", "🔍 Anomalies", "🌳 Traces", "📋 Functions", "🤖 AI Analysis"])

	with tab1:
		st.subheader("Top Functions by Performance")
		lb = leaderboard(df, limit=15)
		if not lb.empty:
			# Format the dataframe
			lb_display = lb.copy()
			lb_display["avg"] = lb_display["avg"].round(1)
			lb_display["p50"] = lb_display["p50"].round(1)
			lb_display["p95"] = lb_display["p95"].round(1)
			lb_display["p99"] = lb_display["p99"].round(1)
			lb_display["mx"] = lb_display["mx"].round(1)
			lb_display["errorRate"] = lb_display["errorRate"].round(2)
			lb_display.columns = ["Function", "Calls", "Avg (ms)", "P50 (ms)", "P95 (ms)", "P99 (ms)", "Max (ms)", "Errors", "Error %"]
			st.dataframe(lb_display, use_container_width=True, height=400)
		else:
			st.info("No data available yet")

		# Function selection for detailed view
		if not df.empty:
			st.subheader("📈 Function Performance Analysis")
			fn_list = sorted(df["fn"].unique())
			fn_sel = st.selectbox("Select function to analyze", fn_list, index=0 if fn_list else None, key="fn_select")
			
			if fn_sel:
				fn_df = df[df["fn"] == fn_sel].sort_values("ts")
				
				# Aggregate if requested
				if aggregate and len(fn_df) > 100:
					fn_df = aggregate_data(fn_df, agg_interval)
				
				if not fn_df.empty:
					# Detect anomalies based on selected method
					anomaly_df = fn_df.copy()
					
					if anomaly_method == "Z-Score":
						anomaly_df = detect_anomalies_zscore(df, fn_sel, win, z_thresh)
						if aggregate and len(anomaly_df) > 100:
							anomaly_df = aggregate_data(anomaly_df, agg_interval)
						anomaly_df["anomaly"] = anomaly_df.get("anomaly_zscore", False)
						# Add anomaly types
						anomaly_df["anomaly_type"] = anomaly_df.apply(
							lambda row: classify_anomaly_type(row, df, fn_sel) if row.get("anomaly", False) else "Normal",
							axis=1
						)
					elif anomaly_method == "Percentile":
						anomaly_df = detect_anomalies_percentile(df, fn_sel, percentile_thresh)
						if aggregate and len(anomaly_df) > 100:
							anomaly_df = aggregate_data(anomaly_df, agg_interval)
						anomaly_df["anomaly"] = anomaly_df.get("anomaly_percentile", False)
						anomaly_df["anomaly_type"] = anomaly_df.apply(
							lambda row: classify_anomaly_type(row, df, fn_sel) if row.get("anomaly", False) else "Normal",
							axis=1
						)
					elif anomaly_method == "IQR":
						anomaly_df = detect_anomalies_iqr(df, fn_sel, iqr_mult)
						if aggregate and len(anomaly_df) > 100:
							anomaly_df = aggregate_data(anomaly_df, agg_interval)
						anomaly_df["anomaly"] = anomaly_df.get("anomaly_iqr", False)
						anomaly_df["anomaly_type"] = anomaly_df.apply(
							lambda row: classify_anomaly_type(row, df, fn_sel) if row.get("anomaly", False) else "Normal",
							axis=1
						)
					elif anomaly_method == "MAD":
						anomaly_df = detect_anomalies_mad(df, fn_sel, mad_thresh)
						if aggregate and len(anomaly_df) > 100:
							anomaly_df = aggregate_data(anomaly_df, agg_interval)
						anomaly_df["anomaly"] = anomaly_df.get("anomaly_mad", False)
						anomaly_df["anomaly_type"] = anomaly_df.apply(
							lambda row: classify_anomaly_type(row, df, fn_sel) if row.get("anomaly", False) else "Normal",
							axis=1
						)
					else:  # All Methods
						anomaly_df = detect_anomalies_zscore(df, fn_sel, win, z_thresh)
						anomaly_df = detect_anomalies_percentile(anomaly_df, fn_sel, percentile_thresh)
						anomaly_df = detect_anomalies_iqr(anomaly_df, fn_sel, iqr_mult)
						anomaly_df = detect_anomalies_mad(anomaly_df, fn_sel, mad_thresh)
						if aggregate and len(anomaly_df) > 100:
							anomaly_df = aggregate_data(anomaly_df, agg_interval)
						# Combine all methods (OR logic - flagged by any method)
						anomaly_df["anomaly"] = (
							anomaly_df.get("anomaly_zscore", False) |
							anomaly_df.get("anomaly_percentile", False) |
							anomaly_df.get("anomaly_iqr", False) |
							anomaly_df.get("anomaly_mad", False)
						)
						anomaly_df["anomaly_type"] = anomaly_df.apply(
							lambda row: classify_anomaly_type(row, df, fn_sel) if row.get("anomaly", False) else "Normal",
							axis=1
						)
					
					# Create visualization
					if HAS_PLOTLY:
						fig = go.Figure()
						
						# Normal points
						normal = anomaly_df[~anomaly_df.get("anomaly", False)]
						if not normal.empty:
							fig.add_trace(go.Scatter(
								x=normal["ts"],
								y=normal["durMs"],
								mode='lines+markers',
								name='Normal',
								marker=dict(color='#1f77b4', size=4),
								line=dict(width=1, color='#1f77b4'),
								opacity=0.7
							))
						
						# Anomaly points
						anomalies = anomaly_df[anomaly_df.get("anomaly", False)]
						if not anomalies.empty:
							fig.add_trace(go.Scatter(
								x=anomalies["ts"],
								y=anomalies["durMs"],
								mode='markers',
								name='🚨 Anomaly',
								marker=dict(color='red', size=10, symbol='x', line=dict(width=2)),
								hovertemplate='<b>Anomaly Detected</b><br>Time: %{x}<br>Duration: %{y:.1f}ms<extra></extra>'
							))
						
						# Rolling mean line
						if "mean" in anomaly_df.columns and anomaly_df["mean"].notna().any():
							fig.add_trace(go.Scatter(
								x=anomaly_df["ts"],
								y=anomaly_df["mean"],
								mode='lines',
								name='Rolling Mean',
								line=dict(color='green', width=2, dash='dash')
							))
							
							# Std bands
							if "std" in anomaly_df.columns:
								mean = anomaly_df["mean"]
								std = anomaly_df["std"]
								fig.add_trace(go.Scatter(
									x=anomaly_df["ts"],
									y=mean + std,
									mode='lines',
									name='Mean + Std',
									line=dict(width=0),
									showlegend=False
								))
								fig.add_trace(go.Scatter(
									x=anomaly_df["ts"],
									y=mean - std,
									mode='lines',
									name='Mean - Std',
									line=dict(width=0),
									fill='tonexty',
									fillcolor='rgba(0,100,80,0.15)',
									showlegend=False
								))
						
						fig.update_layout(
							title=f"Latency Timeline: {fn_sel.split('.')[-1]}",
							xaxis_title="Time",
							yaxis_title="Duration (ms)",
							hovermode='x unified',
							height=450,
							template="plotly_white",
							showlegend=True
						)
						st.plotly_chart(fig, use_container_width=True)
					
					# Anomaly statistics
					if "anomaly" in anomaly_df.columns:
						anom_count = anomaly_df["anomaly"].sum()
						anom_pct = (anom_count / len(anomaly_df)) * 100 if len(anomaly_df) > 0 else 0
						if anom_count > 0:
							st.warning(f"🚨 **{anom_count} anomalies detected** ({anom_pct:.1f}% of calls)")

	with tab2:
		st.subheader("🔍 Anomaly Detection Results")
		
		if df.empty:
			st.info("No data available yet")
		else:
			# Get all anomalies across all functions
			all_anomalies = []
			for fn in df["fn"].unique():
				fn_df = df[df["fn"] == fn]
				if len(fn_df) < 5:
					continue
				
				if anomaly_method == "Z-Score":
					anom_df = detect_anomalies_zscore(df, fn, win, z_thresh)
					anom_df["anomaly"] = anom_df.get("anomaly_zscore", False)
				elif anomaly_method == "Percentile":
					anom_df = detect_anomalies_percentile(df, fn, percentile_thresh)
					anom_df["anomaly"] = anom_df.get("anomaly_percentile", False)
				elif anomaly_method == "IQR":
					anom_df = detect_anomalies_iqr(df, fn, iqr_mult)
					anom_df["anomaly"] = anom_df.get("anomaly_iqr", False)
				elif anomaly_method == "MAD":
					anom_df = detect_anomalies_mad(df, fn, mad_thresh)
					anom_df["anomaly"] = anom_df.get("anomaly_mad", False)
				else:  # All Methods
					anom_df = detect_anomalies_zscore(df, fn, win, z_thresh)
					anom_df = detect_anomalies_percentile(anom_df, fn, percentile_thresh)
					anom_df = detect_anomalies_iqr(anom_df, fn, iqr_mult)
					anom_df = detect_anomalies_mad(anom_df, fn, mad_thresh)
					anom_df["anomaly"] = (
						anom_df.get("anomaly_zscore", False) |
						anom_df.get("anomaly_percentile", False) |
						anom_df.get("anomaly_iqr", False) |
						anom_df.get("anomaly_mad", False)
					)
				
				anom_subset = anom_df[anom_df.get("anomaly", False)]
				if not anom_subset.empty:
					# Classify anomaly types
					anom_subset = anom_subset.copy()
					anom_subset["anomaly_type"] = anom_subset.apply(
						lambda row: classify_anomaly_type(row, df, fn), axis=1
					)
					all_anomalies.append(anom_subset)
			
			if all_anomalies:
				combined_anomalies = pd.concat(all_anomalies).sort_values("ts", ascending=False)
				
				# Show anomaly type distribution
				if "anomaly_type" in combined_anomalies.columns:
					type_counts = combined_anomalies["anomaly_type"].value_counts()
					col1, col2 = st.columns([2, 1])
					with col1:
						st.markdown("**Anomaly Types Distribution**")
						if HAS_PLOTLY:
							fig = go.Figure(data=[go.Bar(
								x=type_counts.index,
								y=type_counts.values,
								marker_color='lightcoral'
							)])
							fig.update_layout(
								title="Anomaly Types",
								xaxis_title="Type",
								yaxis_title="Count",
								height=300
							)
							st.plotly_chart(fig, use_container_width=True)
					with col2:
						st.markdown("**Breakdown**")
						for atype, count in type_counts.items():
							st.metric(atype, count)
				
				anom_display = combined_anomalies[["ts", "fn", "durMs", "anomaly_type", "exc", "excType", "thread", "depth"]].head(500)
				anom_display["fn"] = anom_display["fn"].apply(lambda x: x.split(".")[-1] if "." in x else x)
				st.dataframe(anom_display, use_container_width=True, height=600)
			else:
				st.success("✅ No anomalies detected with current settings")

	with tab3:
		st.subheader("🌳 Call Trace Explorer")
		if df.empty:
			st.info("No data available yet")
		else:
			recent = df.tail(5000)  # Limit for performance
			graph = build_trace(recent)
			roots = graph.get(-1, [])
			st.caption(f"📊 {len(roots)} root calls | {len(recent)} total nodes")
			
			if roots:
				root_sel = st.selectbox("Select root call", roots[-100:], key="root_select")
				if root_sel:
					# Build tree visualization
					def get_children(call_id, depth=0, max_depth=5):
						if depth > max_depth:
							return []
						children = graph.get(call_id, [])
						result = []
						for child in children[:10]:  # Limit children
							child_row = recent[recent["callId"] == child]
							if not child_row.empty:
								row = child_row.iloc[0]
								result.append({
									"callId": child,
									"function": row["fn"].split(".")[-1],
									"duration": f"{row['durMs']:.1f}ms",
									"depth": depth + 1
								})
								result.extend(get_children(child, depth + 1, max_depth))
						return result
					
					children_data = get_children(root_sel)
					if children_data:
						children_df = pd.DataFrame(children_data)
						st.dataframe(children_df, use_container_width=True)
					else:
						st.info("No child calls found")

	with tab4:
		st.subheader("📋 Function Details")
		if df.empty:
			st.info("No data available yet")
		else:
			fn_detail = st.selectbox("Select function", sorted(df["fn"].unique()), key="fn_detail")
			if fn_detail:
				fn_data = df[df["fn"] == fn_detail]
				col1, col2, col3, col4 = st.columns(4)
				with col1:
					st.metric("Total Calls", len(fn_data))
				with col2:
					st.metric("Avg Duration", f"{fn_data['durMs'].mean():.1f}ms")
				with col3:
					st.metric("Max Duration", f"{fn_data['durMs'].max():.1f}ms")
				with col4:
					st.metric("Error Rate", f"{(fn_data['exc'].sum() / len(fn_data) * 100):.2f}%")
				
				# Distribution chart
				if HAS_PLOTLY and len(fn_data) > 0:
					fig = go.Figure()
					fig.add_trace(go.Histogram(
						x=fn_data["durMs"],
						nbinsx=30,
						name="Duration Distribution"
					))
					fig.update_layout(
						title="Duration Distribution",
						xaxis_title="Duration (ms)",
						yaxis_title="Frequency",
						height=300
					)
					st.plotly_chart(fig, use_container_width=True)

	with tab5:
		st.subheader("🤖 AI-Powered Anomaly Analysis")
		st.markdown("Get intelligent insights and recommendations from OpenAI based on detected anomalies")
		
		if not HAS_OPENAI:
			st.warning("⚠️ OpenAI package not installed. Install with: `pip install openai`")
			st.info("The AI analysis feature requires the OpenAI Python package.")
		else:
			# Get OpenAI API key from environment variable
			api_key = os.getenv("OPENAI_API_KEY")
			
			if not api_key:
				st.error("⚠️ OpenAI API key not found!")
				st.info("""
				Please set your OpenAI API key in one of these ways:
				
				1. **Create a `.env` file** in the dashboard directory with:
				   ```
				   OPENAI_API_KEY=your-api-key-here
				   ```
				
				2. **Set environment variable**:
				   ```bash
				   export OPENAI_API_KEY=your-api-key-here
				   ```
				
				3. **Windows**:
				   ```cmd
				   set OPENAI_API_KEY=your-api-key-here
				   ```
				
				Get your API key at: https://platform.openai.com/api-keys
				""")
				st.stop()
			else:
				st.success("✅ OpenAI API key loaded from environment")
			
			# Model selection
			model = st.selectbox(
				"Model",
				["gpt-4o-mini", "gpt-4o", "gpt-3.5-turbo"],
				index=0,
				help="Choose OpenAI model (gpt-4o-mini is recommended for cost efficiency)"
			)
			
			if df.empty:
				st.info("No data available yet. Wait for anomalies to be detected.")
			else:
				# Collect all anomalies
				all_anomalies_for_ai = []
				for fn in df["fn"].unique():
					fn_df = df[df["fn"] == fn]
					if len(fn_df) < 5:
						continue
					
					if anomaly_method == "Z-Score":
						anom_df = detect_anomalies_zscore(df, fn, win, z_thresh)
						anom_df["anomaly"] = anom_df.get("anomaly_zscore", False)
					elif anomaly_method == "Percentile":
						anom_df = detect_anomalies_percentile(df, fn, percentile_thresh)
						anom_df["anomaly"] = anom_df.get("anomaly_percentile", False)
					elif anomaly_method == "IQR":
						anom_df = detect_anomalies_iqr(df, fn, iqr_mult)
						anom_df["anomaly"] = anom_df.get("anomaly_iqr", False)
					elif anomaly_method == "MAD":
						anom_df = detect_anomalies_mad(df, fn, mad_thresh)
						anom_df["anomaly"] = anom_df.get("anomaly_mad", False)
					else:  # All Methods
						anom_df = detect_anomalies_zscore(df, fn, win, z_thresh)
						anom_df = detect_anomalies_percentile(anom_df, fn, percentile_thresh)
						anom_df = detect_anomalies_iqr(anom_df, fn, iqr_mult)
						anom_df = detect_anomalies_mad(anom_df, fn, mad_thresh)
						anom_df["anomaly"] = (
							anom_df.get("anomaly_zscore", False) |
							anom_df.get("anomaly_percentile", False) |
							anom_df.get("anomaly_iqr", False) |
							anom_df.get("anomaly_mad", False)
						)
					
					anom_subset = anom_df[anom_df.get("anomaly", False)]
					if not anom_subset.empty:
						# Classify anomaly types
						anom_subset = anom_subset.copy()
						anom_subset["anomaly_type"] = anom_subset.apply(
							lambda row: classify_anomaly_type(row, df, fn), axis=1
						)
						all_anomalies_for_ai.append(anom_subset)
				
				if not all_anomalies_for_ai:
					st.info("No anomalies detected. AI analysis requires anomalies to be present.")
				else:
					combined_anomalies_ai = pd.concat(all_anomalies_for_ai).sort_values("ts", ascending=False)
					
					# Limit to most recent anomalies for analysis
					recent_anomalies = combined_anomalies_ai.head(100)
					
					st.markdown(f"**Analyzing {len(recent_anomalies)} recent anomalies...**")
					
					# Show summary
					col1, col2, col3 = st.columns(3)
					with col1:
						st.metric("Total Anomalies", len(combined_anomalies_ai))
					with col2:
						st.metric("Functions Affected", combined_anomalies_ai["fn"].nunique())
					with col3:
						if "anomaly_type" in combined_anomalies_ai.columns:
							most_common = combined_anomalies_ai["anomaly_type"].mode()[0] if len(combined_anomalies_ai["anomaly_type"].mode()) > 0 else "N/A"
							st.metric("Most Common Type", most_common)
					
					# Analyze button
					if st.button("🔍 Analyze with AI", type="primary"):
						if not api_key:
							st.error("OpenAI API key is required. Please set OPENAI_API_KEY in .env file or environment variable.")
						else:
							with st.spinner("🤖 AI is analyzing anomalies... This may take a few seconds."):
								analysis = analyze_anomalies_with_ai(recent_anomalies, api_key, model)
							
							if "error" in analysis:
								st.error(f"Error: {analysis['error']}")
							else:
								# Display analysis results
								st.success("✅ Analysis complete!")
								
								# Root cause
								if "root_cause" in analysis:
									st.markdown("### 🔍 Root Cause Analysis")
									st.info(analysis["root_cause"])
								
								# Severity
								if "severity" in analysis:
									severity = analysis["severity"]
									severity_colors = {
										"Low": "🟢",
										"Medium": "🟡",
										"High": "🟠",
										"Critical": "🔴"
									}
									icon = severity_colors.get(severity, "⚪")
									st.markdown(f"### {icon} Severity Assessment")
									st.warning(f"**{severity}**")
								
								# Recommendations
								if "recommendations" in analysis:
									st.markdown("### 💡 Recommendations")
									recs = analysis["recommendations"]
									if isinstance(recs, list):
										for i, rec in enumerate(recs, 1):
											st.markdown(f"{i}. {rec}")
									else:
										st.markdown(recs)
								
								# Patterns
								if "patterns" in analysis:
									st.markdown("### 📊 Patterns Detected")
									st.info(analysis["patterns"])
								
								# Risk assessment
								if "risk_assessment" in analysis:
									st.markdown("### ⚠️ Risk Assessment")
									st.error(analysis["risk_assessment"])
								
								# Raw response (collapsible)
								with st.expander("📄 View Raw AI Response"):
									st.text(analysis.get("raw_response", analysis.get("analysis", "No response")))
					
					# Show recent anomalies being analyzed
					with st.expander("📋 View Anomalies Being Analyzed"):
						display_df = recent_anomalies[["ts", "fn", "durMs", "anomaly_type", "exc", "excType"]].copy()
						display_df["fn"] = display_df["fn"].apply(lambda x: x.split(".")[-1] if "." in x else x)
						st.dataframe(display_df, use_container_width=True)

	# Auto-refresh
	time.sleep(refresh_sec)
	st.rerun()


if __name__ == "__main__":
	main()
