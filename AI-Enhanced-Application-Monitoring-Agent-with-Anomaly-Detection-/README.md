# AI-Based Application Performance Monitoring (APM) System

## Overview

This is a comprehensive Application Performance Monitoring (APM) system designed for Java applications, featuring real-time performance tracking, advanced anomaly detection, and AI-powered analysis. The system consists of two main components:

1. **APM Java Agent**: A lightweight, bytecode-instrumentation-based monitoring agent that captures method-level execution data
2. **AI-Powered Dashboard**: A real-time Streamlit-based dashboard with multi-algorithm anomaly detection and OpenAI integration for intelligent insights

The system provides deep observability into application performance, automatically detecting anomalies, tracking call hierarchies, and offering actionable recommendations through AI analysis.

---

## Table of Contents

- [System Architecture](#system-architecture)
- [Component Structure](#component-structure)
- [Data Flow](#data-flow)
- [Core Components](#core-components)
- [Anomaly Detection System](#anomaly-detection-system)
- [Dashboard Features](#dashboard-features)
- [System Design Principles](#system-design-principles)
- [Performance Considerations](#performance-considerations)

---

## System Architecture

### High-Level Architecture

```
┌─────────────────────────────────────────────────────────────────┐
│                    Java Application (Target)                     │
│  ┌───────────────────────────────────────────────────────────┐  │
│  │         Application Code (e.g., ECommerceApp)              │  │
│  │  - API Endpoints                                           │  │
│  │  - Service Layer                                           │  │
│  │  - Database Operations                                     │  │
│  │  - External Service Calls                                  │  │
│  └───────────────────────────────────────────────────────────┘  │
└───────────────────────────┬─────────────────────────────────────┘
                            │
                            │ Bytecode Instrumentation
                            │ (Java Agent)
                            ▼
┌─────────────────────────────────────────────────────────────────┐
│                     APM Java Agent                               │
│  ┌──────────────┐  ┌──────────────┐  ┌──────────────┐         │
│  │ Byte Buddy   │→ │ MethodAdvice │→ │ CallContext  │         │
│  │ Instrumentation│ │  (Enter/Exit)│  │ (Thread-Local)│         │
│  └──────────────┘  └──────────────┘  └──────────────┘         │
│         │                  │                  │                  │
│         └──────────────────┼──────────────────┘                  │
│                            │                                     │
│                  ┌─────────▼──────────┐                         │
│                  │ FunctionCallRecord │                         │
│                  │  (Data Structure)  │                         │
│                  └─────────┬──────────┘                         │
│                            │                                     │
│                  ┌─────────▼──────────┐                         │
│                  │  FunctionLogger    │                         │
│                  └─────────┬──────────┘                         │
│                            │                                     │
│                  ┌─────────▼──────────┐                         │
│                  │  AsyncExporter     │                         │
│                  │  (Non-blocking)    │                         │
│                  └─────────┬──────────┘                         │
└────────────────────────────┼─────────────────────────────────────┘
                             │
                             │ JSON Lines (JSONL)
                             │ Asynchronous File Write
                             ▼
┌─────────────────────────────────────────────────────────────────┐
│                    Log File (apm.jsonl)                         │
│  - Function call records                                        │
│  - Execution metrics                                            │
│  - Exception details                                            │
│  - Call hierarchy                                               │
└───────────────────────────┬─────────────────────────────────────┘
                            │
                            │ Tail & Parse
                            ▼
┌─────────────────────────────────────────────────────────────────┐
│              AI-Powered Dashboard (Streamlit)                   │
│  ┌──────────────────────────────────────────────────────────┐  │
│  │  Data Processing Layer                                    │  │
│  │  - Tailer (File Tailing)                                  │  │
│  │  - Record Parser                                          │  │
│  │  - DataFrame Management                                   │  │
│  └──────────────────────────────────────────────────────────┘  │
│                            │                                     │
│  ┌─────────────────────────┼─────────────────────────────────┐  │
│  │  Anomaly Detection Engine                                 │  │
│  │  - Z-Score Detection                                      │  │
│  │  - Percentile-Based                                       │  │
│  │  - IQR (Interquartile Range)                              │  │
│  │  - MAD (Median Absolute Deviation)                        │  │
│  │  - Anomaly Classification                                 │  │
│  └─────────────────────────┼─────────────────────────────────┘  │
│                            │                                     │
│  ┌─────────────────────────┼─────────────────────────────────┐  │
│  │  Visualization Layer                                     │  │
│  │  - Real-time KPIs                                        │  │
│  │  - Performance Charts                                    │  │
│  │  - Anomaly Visualization                                 │  │
│  │  - Call Trace Explorer                                   │  │
│  └─────────────────────────┼─────────────────────────────────┘  │
│                            │                                     │
│  ┌─────────────────────────┼─────────────────────────────────┐  │
│  │  AI Analysis Module                                      │  │
│  │  - OpenAI Integration                                    │  │
│  │  - Root Cause Analysis                                   │  │
│  │  - Recommendations                                       │  │
│  │  - Risk Assessment                                       │  │
│  └──────────────────────────────────────────────────────────┘  │
└─────────────────────────────────────────────────────────────────┘
```

### Architecture Layers

1. **Instrumentation Layer** (Java Agent)
   - Bytecode manipulation using Byte Buddy
   - Non-intrusive method interception
   - Thread-safe context management

2. **Data Collection Layer** (Java Agent)
   - Method entry/exit tracking
   - Execution time measurement
   - Exception capture
   - Call hierarchy maintenance

3. **Data Export Layer** (Java Agent)
   - Asynchronous logging
   - Non-blocking file I/O
   - Queue-based buffering

4. **Data Processing Layer** (Dashboard)
   - Real-time log tailing
   - JSON parsing and validation
   - DataFrame management
   - Memory-efficient buffering

5. **Analysis Layer** (Dashboard)
   - Statistical anomaly detection
   - Pattern recognition
   - Trend analysis
   - AI-powered insights

6. **Visualization Layer** (Dashboard)
   - Real-time dashboards
   - Interactive charts
   - Trace visualization
   - KPI monitoring

---

## Component Structure

### APM Java Agent Components

#### 1. **BasicAgent.java**
- **Purpose**: Main entry point for the Java agent
- **Responsibilities**:
  - Agent initialization via `premain()` method
  - Configuration loading from agent arguments
  - Byte Buddy agent builder setup
  - Package filtering and class matching
  - Instrumentation rule application

- **Key Features**:
  - Dynamic package configuration (file-based or default)
  - System class exclusion (java.*, jdk.*, sun.*, etc.)
  - Synthetic and bridge method filtering
  - Configurable instrumentation scope

#### 2. **MethodAdvice.java**
- **Purpose**: Defines bytecode advice for method interception
- **Responsibilities**:
  - Method entry hook (`@Advice.OnMethodEnter`)
  - Method exit hook (`@Advice.OnMethodExit`)
  - Sampling decision logic
  - Call depth validation
  - Exception detection

- **Key Features**:
  - Configurable sampling rate
  - Maximum call depth protection
  - Exception propagation tracking
  - Debug mode support

#### 3. **CallContext.java**
- **Purpose**: Thread-local call stack management
- **Responsibilities**:
  - Maintain per-thread call stacks
  - Track parent-child relationships
  - Manage call depth
  - Thread-safe context isolation

- **Key Features**:
  - ThreadLocal storage for isolation
  - Stack-based hierarchy tracking
  - Automatic depth calculation
  - Parent call ID tracking

#### 4. **FunctionCallRecord.java**
- **Purpose**: Data structure for method call metadata
- **Responsibilities**:
  - Store execution metrics
  - Track timing information
  - Capture exception details
  - Generate JSON representation

- **Data Fields**:
  - `callId`: Unique identifier for the call
  - `parentCallId`: Parent call identifier (-1 for root)
  - `functionName`: Fully qualified method name
  - `startNanos`: Start time in nanoseconds
  - `startEpochMs`: Start time in epoch milliseconds
  - `endNanos`: End time in nanoseconds
  - `durationMs`: Execution duration in milliseconds
  - `threadId`: Thread identifier
  - `threadName`: Thread name
  - `depth`: Call stack depth
  - `exceptionThrown`: Boolean flag
  - `exceptionType`: Exception class name
  - `exceptionMessage`: Exception message (truncated)

#### 5. **FunctionLogger.java**
- **Purpose**: Logging and metrics aggregation
- **Responsibilities**:
  - Filter short-duration calls
  - Format records as JSON
  - Submit to async exporter
  - Track short call counters
  - Track max depth violations

- **Key Features**:
  - Configurable minimum duration threshold
  - JSON serialization
  - Metrics aggregation
  - Fallback to stdout if no log file

#### 6. **AsyncExporter.java**
- **Purpose**: Asynchronous, non-blocking log export
- **Responsibilities**:
  - Queue-based buffering
  - Background thread management
  - File I/O operations
  - Shutdown hook integration
  - Health monitoring

- **Key Features**:
  - LinkedBlockingQueue for buffering (10,000 capacity)
  - Daemon thread for background processing
  - Automatic flush on shutdown
  - Health reporter thread
  - Drop-on-full policy (prevents blocking)

#### 7. **Config.java**
- **Purpose**: Centralized configuration management
- **Configuration Parameters**:
  - `MIN_FUNCTION_COLLECTION_DURATION_MS`: Minimum call duration to log (default: 10ms)
  - `MAX_DEPTH`: Maximum call stack depth (default: 10)
  - `SAMPLING`: Sampling rate 0.0-1.0 (default: 1.0 = 100%)
  - `packagesPath`: Path to package configuration file
  - `DEBUG_ENTRY_EXIT`: Enable debug logging (default: false)
  - `LOG_FILE`: Path to output log file

- **Key Features**:
  - Agent argument parsing (key=value format)
  - Runtime configuration
  - Default value handling
  - Package file loading

#### 8. **Metrics.java**
- **Purpose**: Metrics collection and reporting
- **Responsibilities**:
  - Track max depth violations
  - Aggregate metrics
  - Provide reporting interface

### Dashboard Components

#### 1. **app.py (Main Dashboard)**
- **Purpose**: Streamlit-based real-time monitoring dashboard
- **Key Modules**:

  - **Record Class**: Data model for parsed APM records
  - **Tailer Class**: File tailing with buffering
  - **Anomaly Detection Functions**:
    - `detect_anomalies_zscore()`: Statistical z-score detection
    - `detect_anomalies_percentile()`: Percentile-based detection
    - `detect_anomalies_iqr()`: Interquartile range method
    - `detect_anomalies_mad()`: Median absolute deviation
    - `classify_anomaly_type()`: Anomaly classification

  - **AI Analysis Functions**:
    - `analyze_anomalies_with_ai()`: OpenAI integration
    - Root cause analysis
    - Severity assessment
    - Recommendations generation

  - **Utility Functions**:
    - `compute_kpis()`: Key performance indicators
    - `leaderboard()`: Function performance ranking
    - `aggregate_data()`: Time-based aggregation
    - `build_trace()`: Call hierarchy graph

#### 2. **Dashboard Tabs**:
  - **Performance Tab**: Function leaderboard, latency charts, distribution analysis
  - **Anomalies Tab**: Anomaly detection results, type distribution, detailed table
  - **Traces Tab**: Call trace explorer, tree visualization
  - **Functions Tab**: Per-function detailed metrics
  - **AI Analysis Tab**: AI-powered insights and recommendations

---

## Data Flow

### 1. Method Execution Flow

```
Method Call
    │
    ▼
MethodAdvice.onEnter()
    │
    ├─→ Config.shouldSample() ──→ [No] ──→ Skip (return -1)
    │
    └─→ [Yes]
        │
        ├─→ CallContext.getDepth() >= MAX_DEPTH ──→ [Yes] ──→ Skip (increment counter)
        │
        └─→ [No]
            │
            ├─→ CallContext.enter() ──→ Create FunctionCallRecord
            │                              │
            │                              ├─→ Generate callId
            │                              ├─→ Record start time
            │                              ├─→ Get parent callId from stack
            │                              └─→ Push to thread-local stack
            │
            └─→ Return callId to MethodAdvice
                │
                ▼
            Method Execution (actual application code)
                │
                ▼
MethodAdvice.onExit()
    │
    ├─→ CallContext.exit(throwable)
    │       │
    │       ├─→ Pop from thread-local stack
    │       ├─→ record.markCompletion(throwable)
    │       │       │
    │       │       ├─→ Calculate duration
    │       │       ├─→ Capture exception (if any)
    │       │       └─→ Mark as completed
    │       │
    │       └─→ FunctionLogger.log(record)
    │               │
    │               ├─→ Check duration < MIN_DURATION ──→ [Yes] ──→ Increment short call counter
    │               │
    │               └─→ [No]
    │                       │
    │                       ├─→ record.toJson() ──→ Generate JSON string
    │                       │
    │                       └─→ AsyncExporter.submit(jsonLine)
    │                               │
    │                               ├─→ queue.offer(jsonLine)
    │                               │       │
    │                               ├─→ [Queue Full] ──→ Drop (increment dropped counter)
    │                               │
    │                               └─→ [Success] ──→ Queued for background processing
```

### 2. Async Export Flow

```
AsyncExporter Thread (Background)
    │
    ▼
queue.take() ──→ Block until record available
    │
    ▼
Write to File (BufferedWriter)
    │
    ├─→ Flush to disk
    │
    └─→ Continue polling queue
        │
        └─→ [Shutdown] ──→ Shutdown Hook
                │
                └─→ Flush remaining queue items
```

### 3. Dashboard Data Flow

```
Log File (apm.jsonl)
    │
    ▼
Tailer.poll()
    │
    ├─→ Read new lines from file
    │
    ├─→ Record.from_json() ──→ Parse JSON
    │       │
    │       └─→ Create Record object
    │
    └─→ Append to buffer (deque, max 200K records)
        │
        ▼
tailer.to_dataframe()
    │
    ├─→ Convert buffer to pandas DataFrame
    │
    ├─→ Parse timestamps
    │
    └─→ Return DataFrame
        │
        ▼
Dashboard Processing
    │
    ├─→ compute_kpis() ──→ Calculate metrics
    │
    ├─→ leaderboard() ──→ Function rankings
    │
    ├─→ detect_anomalies_*() ──→ Anomaly detection
    │       │
    │       ├─→ Z-Score calculation
    │       ├─→ Percentile thresholds
    │       ├─→ IQR bounds
    │       └─→ MAD scores
    │
    ├─→ classify_anomaly_type() ──→ Anomaly classification
    │
    ├─→ build_trace() ──→ Call hierarchy graph
    │
    └─→ analyze_anomalies_with_ai() ──→ OpenAI analysis
            │
            ├─→ Prepare summary data
            ├─→ Send to OpenAI API
            └─→ Parse and display results
```

### 4. JSON Record Format

Each record in the log file follows this structure:

```json
{
  "callId": 12345,
  "parentId": 12344,
  "fn": "org.example.ECommerceApp.handleCheckout(int, java.lang.String)",
  "ts": 1704067200000,
  "durMs": 245,
  "exc": false,
  "excType": null,
  "excMsg": null,
  "threadId": 1,
  "thread": "main",
  "depth": 2
}
```

**Field Descriptions**:
- `callId`: Unique identifier for this method call
- `parentId`: Call ID of the parent method (-1 for root calls)
- `fn`: Fully qualified method name
- `ts`: Timestamp in epoch milliseconds
- `durMs`: Execution duration in milliseconds
- `exc`: Boolean indicating if an exception was thrown
- `excType`: Exception class name (if exception thrown)
- `excMsg`: Exception message, truncated to 512 characters (if exception thrown)
- `threadId`: Thread identifier
- `thread`: Thread name
- `depth`: Call stack depth (0 = root)

---

## Core Components

### Bytecode Instrumentation

The system uses **Byte Buddy** for runtime bytecode manipulation. This approach:

- **Non-intrusive**: No code changes required in the target application
- **Transparent**: Works with existing compiled bytecode
- **Efficient**: Minimal performance overhead
- **Flexible**: Dynamic instrumentation rules

**Instrumentation Process**:
1. Agent loads via `-javaagent` JVM argument
2. `premain()` method executes before main application
3. Byte Buddy agent builder configured
4. Classes matching package patterns are transformed
5. Method advice injected at bytecode level
6. Transformed classes loaded by JVM

### Thread-Local Call Context

The `CallContext` class uses `ThreadLocal<Stack<FunctionCallRecord>>` to maintain per-thread call stacks. This design:

- **Thread-safe**: Each thread has its own isolated stack
- **Hierarchical**: Tracks parent-child relationships
- **Efficient**: O(1) push/pop operations
- **Depth-aware**: Automatic depth calculation

### Asynchronous Logging

The `AsyncExporter` implements a producer-consumer pattern:

- **Producer**: Application threads submit records via `submit()`
- **Consumer**: Background daemon thread writes to file
- **Buffer**: LinkedBlockingQueue (10,000 capacity)
- **Policy**: Drop on full (prevents blocking application)
- **Reliability**: Shutdown hook ensures data flush

### Sampling and Filtering

The system implements multiple filtering mechanisms:

1. **Sampling**: Configurable rate (0.0-1.0) to reduce overhead
2. **Duration Filter**: Skip calls shorter than threshold
3. **Depth Limit**: Prevent excessive nesting tracking
4. **Package Filter**: Only instrument specified packages
5. **System Class Exclusion**: Ignore Java/JDK internal classes

---

## Anomaly Detection System

The dashboard implements four statistical anomaly detection algorithms:

### 1. Z-Score Detection

**Algorithm**: Statistical outlier detection using rolling mean and standard deviation

**Method**:
```python
z_score = (value - rolling_mean) / rolling_std
anomaly = abs(z_score) >= threshold
```

**Parameters**:
- `window`: Rolling window size (default: 50)
- `z_thresh`: Z-score threshold (default: 2.5)

**Use Case**: Detects sudden spikes or drops in latency

### 2. Percentile-Based Detection

**Algorithm**: Flags values above a percentile threshold

**Method**:
```python
threshold = percentile(data, percentile_value)
anomaly = value > threshold
```

**Parameters**:
- `percentile`: Percentile threshold (default: 95.0)

**Use Case**: Identifies consistently high-latency calls

### 3. IQR (Interquartile Range) Detection

**Algorithm**: Uses interquartile range to identify outliers

**Method**:
```python
Q1 = data.quantile(0.25)
Q3 = data.quantile(0.75)
IQR = Q3 - Q1
lower_bound = Q1 - multiplier * IQR
upper_bound = Q3 + multiplier * IQR
anomaly = (value < lower_bound) | (value > upper_bound)
```

**Parameters**:
- `multiplier`: IQR multiplier (default: 1.5)

**Use Case**: Robust outlier detection resistant to extreme values

### 4. MAD (Median Absolute Deviation) Detection

**Algorithm**: Uses median-based deviation for robust anomaly detection

**Method**:
```python
median = data.median()
mad = (data - median).abs().median()
modified_z = 0.6745 * (value - median) / mad
anomaly = abs(modified_z) >= threshold
```

**Parameters**:
- `threshold`: MAD threshold (default: 3.0)

**Use Case**: Detects anomalies in non-normal distributions

### Anomaly Classification

The system automatically classifies anomalies into types:

- **Performance Spike**: Sudden large increase (>1.5x P99)
- **Performance Degradation**: Gradual increase over time
- **High Latency**: Consistently above P95
- **Error Anomaly**: Exception thrown
- **Unusually Fast**: Significantly faster than normal (potential caching)
- **Error Pattern**: Recurring error patterns

### Multi-Method Detection

The dashboard supports running all detection methods simultaneously:

- **OR Logic**: Flagged by any method = anomaly
- **Comprehensive**: Captures different types of anomalies
- **Configurable**: Enable/disable individual methods

---

## Dashboard Features

### Real-Time Monitoring

- **Live Updates**: Configurable refresh rate (0.5-5.0 seconds)
- **File Tailing**: Efficient log file monitoring
- **Memory Management**: Configurable buffer size (10K-1M records)
- **Auto-Refresh**: Automatic page updates

### Key Performance Indicators (KPIs)

- **Total Calls**: Total number of method invocations
- **Errors**: Count of exceptions thrown
- **Error Rate**: Percentage of calls with exceptions
- **Average Latency**: Mean execution time
- **P50 Latency**: Median execution time
- **P95 Latency**: 95th percentile execution time
- **P99 Latency**: 99th percentile execution time
- **Max Latency**: Maximum execution time

### Function Leaderboard

- Sorted by P95 latency (most impactful functions first)
- Per-function statistics:
  - Call count
  - Average, P50, P95, P99, Max latencies
  - Error count and error rate

### Performance Charts

- **Latency Timeline**: Time-series chart with anomaly highlighting
- **Rolling Statistics**: Mean and standard deviation bands
- **Anomaly Markers**: Visual indication of detected anomalies
- **Distribution Histograms**: Latency distribution per function

### Anomaly Detection

- **Multi-Algorithm**: Z-Score, Percentile, IQR, MAD
- **Anomaly Table**: Detailed list of anomalous calls
- **Type Distribution**: Breakdown by anomaly type
- **Configurable Thresholds**: Adjustable sensitivity

### Call Trace Explorer

- **Hierarchical Visualization**: Parent-child relationships
- **Root Call Selection**: Choose root calls to explore
- **Depth Limiting**: Configurable maximum depth
- **Function Details**: Duration and metadata per call

### AI-Powered Analysis

- **OpenAI Integration**: GPT-4o-mini, GPT-4o, GPT-3.5-turbo
- **Root Cause Analysis**: Intelligent problem identification
- **Severity Assessment**: Low/Medium/High/Critical
- **Recommendations**: Actionable improvement suggestions
- **Pattern Detection**: Identifies recurring patterns
- **Risk Assessment**: Impact analysis

---

## System Design Principles

### 1. Non-Intrusive Monitoring

- **Zero Code Changes**: No modifications to target application
- **Bytecode Instrumentation**: Transparent method interception
- **Minimal Overhead**: Optimized for low performance impact

### 2. Asynchronous Processing

- **Non-Blocking**: Application threads never block on I/O
- **Queue-Based**: Buffering prevents data loss
- **Background Processing**: Isolated export thread

### 3. Configurable and Flexible

- **Runtime Configuration**: Adjustable via agent arguments
- **Package Filtering**: Selective instrumentation
- **Sampling Control**: Configurable sampling rate
- **Threshold Tuning**: Adjustable anomaly detection sensitivity

### 4. Scalability

- **Memory Efficient**: Configurable buffer limits
- **High Throughput**: Queue-based buffering
- **Drop Policy**: Prevents memory exhaustion
- **Efficient Algorithms**: Optimized data structures

### 5. Reliability

- **Shutdown Hooks**: Ensures data flush on exit
- **Error Handling**: Graceful degradation
- **Health Monitoring**: Built-in statistics reporting
- **Exception Safety**: Robust error handling

### 6. Real-Time Capabilities

- **Live Monitoring**: Real-time dashboard updates
- **File Tailing**: Efficient log monitoring
- **Low Latency**: Minimal processing delay
- **Interactive**: Responsive user interface

---

## Performance Considerations

### Agent Overhead

**Minimization Strategies**:
1. **Sampling**: Configurable sampling rate reduces overhead
2. **Duration Filtering**: Skip short-duration calls
3. **Depth Limiting**: Prevent excessive nesting
4. **Asynchronous Export**: Non-blocking I/O
5. **Efficient Data Structures**: Optimized collections

**Typical Overhead**:
- **Sampling 100%**: ~2-5% CPU overhead
- **Sampling 10%**: ~0.5-1% CPU overhead
- **Memory**: ~10-50MB additional heap (depending on queue size)

### Dashboard Performance

**Optimization Techniques**:
1. **Data Aggregation**: Time-based aggregation for charts
2. **Buffer Limits**: Configurable memory limits
3. **Lazy Loading**: Load data on demand
4. **Efficient Algorithms**: Optimized pandas operations
5. **Chart Optimization**: Configurable data point limits

**Resource Usage**:
- **CPU**: Moderate (pandas/plotly processing)
- **Memory**: Configurable (10K-1M records)
- **I/O**: Efficient file tailing

### Scalability Limits

**Agent**:
- **Throughput**: Handles 10,000+ calls/second
- **Queue Size**: 10,000 records (configurable)
- **Memory**: Minimal (queue-based buffering)

**Dashboard**:
- **Records**: Supports 100K-1M records in memory
- **Refresh Rate**: 0.5-5.0 seconds
- **Concurrent Users**: Streamlit handles multiple sessions

---

## Data Structures

### FunctionCallRecord

```java
class FunctionCallRecord {
    long callId;              // Unique call identifier
    long parentCallId;        // Parent call ID (-1 for root)
    String functionName;      // Fully qualified method name
    long startNanos;          // Start time (nanoseconds)
    long startEpochMs;        // Start time (epoch milliseconds)
    long endNanos;            // End time (nanoseconds)
    long durationMs;          // Execution duration (milliseconds)
    int depth;                // Call stack depth
    long threadId;            // Thread identifier
    String threadName;        // Thread name
    boolean exceptionThrown;  // Exception flag
    String exceptionType;     // Exception class name
    String exceptionMessage;  // Exception message (truncated)
}
```

### Call Hierarchy

The system maintains a tree structure of method calls:

```
Root Call (depth=0)
├── Child Call 1 (depth=1)
│   ├── Grandchild Call 1.1 (depth=2)
│   └── Grandchild Call 1.2 (depth=2)
└── Child Call 2 (depth=1)
    └── Grandchild Call 2.1 (depth=2)
```

**Representation**:
- **In Memory**: Thread-local stack (CallContext)
- **In Log**: Parent-child relationships via `callId` and `parentId`
- **In Dashboard**: Graph structure (parent → children mapping)

---

## Configuration

### Agent Configuration

**Agent Arguments Format**:
```
key1=value1,key2=value2,key3=value3
```

**Available Parameters**:
- `minMs`: Minimum call duration to log (default: 10)
- `maxDepth`: Maximum call stack depth (default: 10)
- `sampling`: Sampling rate 0.0-1.0 (default: 1.0)
- `packages`: Path to package configuration file
- `debug`: Enable debug logging (default: false)
- `logFile`: Path to output log file

**Example**:
```bash
java -javaagent:agent.jar=minMs=10,maxDepth=15,sampling=1.0,debug=false,logFile=C:/temp/apm.jsonl
```

### Package Configuration File

**Format**: Text file with one package per line
```
org.example
com.mycompany.api
com.mycompany.service
# Comments start with #
```

### Dashboard Configuration

**Environment Variables**:
- `APM_LOG`: Path to log file (default: `C:/temp/apm.jsonl`)
- `OPENAI_API_KEY`: OpenAI API key for AI analysis

**Sidebar Controls**:
- **Log file**: Path to JSONL log file
- **Refresh rate**: Update interval (0.5-5.0 seconds)
- **Max rows**: Memory buffer size (10K-1M)
- **Aggregation**: Enable/disable time-based aggregation
- **Anomaly method**: Detection algorithm selection
- **Thresholds**: Algorithm-specific parameters

---

## Integration Points

### Target Application

**Requirements**:
- Java application (JDK 8+)
- No code changes required
- JVM support for `-javaagent`

**Integration**:
```bash
java -javaagent:path/to/agent.jar=config -cp classpath MainClass
```

### External Services

**OpenAI API**:
- Optional integration for AI analysis
- Requires API key
- Supports multiple models (GPT-4o-mini, GPT-4o, GPT-3.5-turbo)
- Configurable timeout and retry logic

**Future Integrations** (Planned):
- Elastic APM
- Prometheus
- Grafana
- Datadog
- New Relic

---

## Error Handling

### Agent Error Handling

1. **Instrumentation Errors**: Logged but don't stop agent
2. **Queue Full**: Records dropped, counter incremented
3. **File I/O Errors**: Logged to stderr, health stats updated
4. **Configuration Errors**: Default values used, warning logged

### Dashboard Error Handling

1. **File Not Found**: Warning displayed, waits for file creation
2. **Parse Errors**: Invalid records skipped, error logged
3. **OpenAI Errors**: Detailed error messages, graceful degradation
4. **Memory Limits**: Buffer automatically trimmed

---

## Security Considerations

### Agent Security

- **Read-Only Instrumentation**: No code modification, only observation
- **Package Filtering**: Limit instrumentation scope
- **System Class Exclusion**: Prevents instrumenting JVM internals
- **No Network Communication**: Local file output only

### Dashboard Security

- **Local File Access**: Reads from local file system
- **OpenAI API**: Secure HTTPS communication
- **API Key Management**: Environment variable or .env file
- **No Data Storage**: All data in memory, no persistence

---

## Future Enhancements

### Planned Features

1. **Distributed Tracing**: Cross-service trace correlation
2. **Metrics Export**: Integration with Prometheus/StatsD
3. **Alerting**: Configurable alerts for anomalies
4. **Historical Analysis**: Long-term trend analysis
5. **Custom Dashboards**: User-defined dashboard configurations
6. **Multi-Application Support**: Monitor multiple applications
7. **Cloud Integration**: AWS CloudWatch, Azure Monitor
8. **Advanced AI Models**: Custom ML models for anomaly detection

### Performance Improvements

1. **Compression**: Compress log files
2. **Batch Processing**: Batch record writes
3. **Database Backend**: Optional database storage
4. **Caching**: Cache frequently accessed data
5. **Parallel Processing**: Multi-threaded anomaly detection

---

## Conclusion

This AI-Based Application Performance Monitoring system provides comprehensive observability for Java applications with minimal overhead. The combination of bytecode instrumentation, asynchronous logging, statistical anomaly detection, and AI-powered analysis creates a powerful monitoring solution that helps identify performance issues, detect anomalies, and provide actionable insights.

The system's modular architecture, configurable components, and extensible design make it suitable for various use cases, from development testing to production monitoring. The real-time dashboard with AI integration provides both technical metrics and intelligent analysis, making it easy to understand application behavior and quickly identify and resolve performance issues.

