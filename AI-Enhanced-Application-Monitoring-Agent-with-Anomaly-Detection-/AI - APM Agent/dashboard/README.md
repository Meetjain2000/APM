# APM Dashboard (Streamlit)

This dashboard tails `apm.jsonl` produced by the Java APM Agent and renders real-time KPIs, charts, anomalies, and traces.

## Setup

1. Install requirements:

```bash
pip install -r requirements.txt
```

2. Configure OpenAI API key (for AI Analysis feature):

Create a `.env` file in the dashboard directory:

```bash
# Copy the example file
cp .env.example .env

# Edit .env and add your OpenAI API key
OPENAI_API_KEY=your-api-key-here
```

Or set it as an environment variable:
```bash
# Linux/Mac
export OPENAI_API_KEY=your-api-key-here

# Windows
set OPENAI_API_KEY=your-api-key-here
```

Get your API key from: https://platform.openai.com/api-keys

3. Run the dashboard:

```bash
# Option 1: Using command line argument
streamlit run app.py -- --log C:/temp/apm.jsonl

# Option 2: Using environment variable
set APM_LOG=C:/temp/apm.jsonl
streamlit run app.py

# Option 3: Default path (C:/temp/apm.jsonl)
streamlit run app.py
```

The dashboard will automatically tail the log file and update in real-time.

## Features

- **KPIs**: Total calls, error rate, P50/P95/P99/Max duration
- **Top Functions Leaderboard**: Sorted by P95 latency with detailed statistics
- **Real-time Timeline**: Per-function latency chart with rolling mean/std and anomaly highlighting
- **Anomaly Detection**: Multiple detection methods (Z-Score, Percentile, IQR, MAD)
- **Anomaly Classification**: Automatic classification of anomaly types (Spike, Degradation, Error, etc.)
- **Anomaly Inspector**: Table of anomalous calls with types, z-scores, exception details, thread info
- **Trace Explorer**: Call tree visualization using `callId`/`parentId` relationships
- **AI-Powered Analysis**: OpenAI integration for intelligent anomaly analysis and recommendations

## Controls (Sidebar)

- **Log file**: Path to `apm.jsonl` file
- **Refresh (sec)**: How often to poll for new records (0.5-5.0s)
- **Rolling window**: Window size for rolling mean/std calculation (10-500)
- **Z-score threshold**: Threshold for anomaly detection (1.0-6.0, default 3.0)
- **Max rows in memory**: Limit memory usage (10K-1M records)

## Notes

- The dashboard automatically creates the log file if it doesn't exist
- Start your Java app with the APM agent **before** or **while** the dashboard is running
- The dashboard will show a warning if the log file doesn't exist yet
