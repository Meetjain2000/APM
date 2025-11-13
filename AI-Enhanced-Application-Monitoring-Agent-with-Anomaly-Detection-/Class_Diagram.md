# Class Diagram - AI-Enhanced APM System

## Overview
This document contains the Class Diagram for the AI-Enhanced Application Performance Monitoring system, showing all classes, their attributes, methods, and relationships.

## Mermaid Class Diagram

```mermaid
classDiagram
    %% Java Agent Package
    class BasicAgent {
        +premain(agentArgs: String, inst: Instrumentation) void
        -loadPackages(packagesPath: String) List~String~
    }
    
    class MethodAdvice {
        +onEnter(method: Method) long
        +onExit(method: Method, callId: long, throwable: Throwable) void
    }
    
    class CallContext {
        -callStack: ThreadLocal~Stack~FunctionCallRecord~~
        +enter(functionName: String) FunctionCallRecord
        +exit(throwable: Throwable) void
        +getDepth() int
    }
    
    class FunctionCallRecord {
        -ID_GENERATOR: AtomicLong
        -callId: long
        -parentCallId: long
        -functionName: String
        -startNanos: long
        -startEpochMs: long
        -endNanos: long
        -durationMs: long
        -threadId: long
        -threadName: String
        -depth: int
        -completed: boolean
        -exceptionThrown: boolean
        -exceptionType: String
        -exceptionMessage: String
        +FunctionCallRecord(parentCallId, functionName, depth, threadId, threadName)
        +getCallId() long
        +getParentCallId() long
        +getFunctionName() String
        +getDurationMs() long
        +isExceptionThrown() boolean
        +getDepth() int
        +getStartEpochMs() long
        +getThreadId() long
        +getThreadName() String
        +markCompletion(throwable: Throwable) void
        +toJson() String
        -escape(s: String) String
        +toString() String
    }
    
    class FunctionLogger {
        -shortCallCounter: ConcurrentHashMap~String, AtomicInteger~
        -maxDepthCounter: ConcurrentHashMap~String, AtomicInteger~
        +log(record: FunctionCallRecord) void
        +incrementShortCallCounter(fn: String) void
        +incrementMaxDepthCounter(fn: String) void
        +reportMetrics() void
    }
    
    class AsyncExporter {
        -queue: LinkedBlockingQueue~String~
        -started: boolean
        -linesWritten: long
        -droppedOffers: long
        -lastError: String
        +startIfNeeded() void
        +submit(jsonLine: String) void
    }
    
    class Config {
        +MIN_FUNCTION_COLLECTION_DURATION_MS: int
        +MAX_DEPTH: int
        +SAMPLING: double
        +packagesPath: String
        +DEBUG_ENTRY_EXIT: boolean
        +LOG_FILE: String
        +shouldSkipShortCalls() boolean
        +shouldSample() boolean
        +loadFromAgentArgs(agentArgs: String) void
        -parseKv(s: String) Map~String, String~
    }
    
    class Metrics {
        -maxDepthCounter: ConcurrentHashMap~String, AtomicInteger~
        +incrementMaxDepthCounter(functionName: String) void
        +reportMetrics() void
    }
    
    class MetricsExporter {
        +export(metricName: String, value: long) void
    }
    
    %% Python Dashboard Classes
    class Record {
        +callId: int
        +parentId: int
        +fn: str
        +ts: int
        +durMs: int
        +exc: bool
        +depth: int
        +threadId: Optional[int]
        +thread: Optional[str]
        +excType: Optional[str]
        +excMsg: Optional[str]
        +from_json(line: str) Optional[Record]
    }
    
    class Tailer {
        -path: str
        -max_rows: int
        -buffer: deque[Record]
        -file: TextIO
        +__init__(path: str, max_rows: int)
        -_open() void
        +poll(max_read: int) int
        +to_dataframe() pd.DataFrame
    }
    
    %% Relationships
    BasicAgent --> Config : uses
    BasicAgent --> AsyncExporter : uses
    
    MethodAdvice --> Config : uses
    MethodAdvice --> CallContext : uses
    MethodAdvice --> FunctionLogger : uses
    
    CallContext --> FunctionCallRecord : creates/manages
    
    FunctionLogger --> Config : uses
    FunctionLogger --> AsyncExporter : uses
    FunctionLogger --> FunctionCallRecord : processes
    
    AsyncExporter --> Config : uses
    
    Tailer --> Record : uses
    
    Record ..> FunctionCallRecord : maps to
```

## Class Descriptions

### Java Agent Package (`com.apm.agent`)

#### BasicAgent
- **Purpose**: Main entry point for the Java agent
- **Key Methods**:
  - `premain()`: Agent initialization, loads configuration, sets up Byte Buddy instrumentation
  - `loadPackages()`: Loads package configuration from file
- **Dependencies**: Config, AsyncExporter, Byte Buddy, Instrumentation

#### MethodAdvice
- **Purpose**: Defines bytecode advice for method interception
- **Key Methods**:
  - `onEnter()`: Called when method is entered, creates call record
  - `onExit()`: Called when method exits, completes call record
- **Dependencies**: Config, CallContext, FunctionLogger

#### CallContext
- **Purpose**: Thread-local call stack management
- **Attributes**:
  - `callStack`: ThreadLocal stack of FunctionCallRecord objects
- **Key Methods**:
  - `enter()`: Creates and pushes new call record to stack
  - `exit()`: Pops and completes call record
  - `getDepth()`: Returns current call stack depth
- **Dependencies**: FunctionCallRecord, ThreadLocal

#### FunctionCallRecord
- **Purpose**: Data structure for method call metadata
- **Attributes**:
  - `callId`: Unique identifier (generated by AtomicLong)
  - `parentCallId`: Parent call identifier (-1 for root)
  - `functionName`: Fully qualified method name
  - `startNanos`, `startEpochMs`: Start timestamps
  - `endNanos`, `durationMs`: End timestamp and duration
  - `threadId`, `threadName`: Thread information
  - `depth`: Call stack depth
  - `exceptionThrown`, `exceptionType`, `exceptionMessage`: Exception details
- **Key Methods**:
  - `markCompletion()`: Calculates duration and captures exception
  - `toJson()`: Serializes to JSON string
- **Dependencies**: AtomicLong

#### FunctionLogger
- **Purpose**: Logging and metrics aggregation
- **Attributes**:
  - `shortCallCounter`: Tracks filtered short calls
  - `maxDepthCounter`: Tracks max depth violations
- **Key Methods**:
  - `log()`: Filters and submits records to AsyncExporter
  - `incrementShortCallCounter()`: Increments counter for filtered calls
  - `incrementMaxDepthCounter()`: Increments counter for depth violations
  - `reportMetrics()`: Reports aggregated metrics
- **Dependencies**: Config, AsyncExporter, FunctionCallRecord, ConcurrentHashMap

#### AsyncExporter
- **Purpose**: Asynchronous, non-blocking log export
- **Attributes**:
  - `queue`: LinkedBlockingQueue for buffering (10,000 capacity)
  - `started`: Flag indicating if exporter is started
  - `linesWritten`: Counter for written lines
  - `droppedOffers`: Counter for dropped records
  - `lastError`: Last error message
- **Key Methods**:
  - `startIfNeeded()`: Starts background thread and shutdown hook
  - `submit()`: Submits JSON line to queue (non-blocking)
- **Dependencies**: Config, LinkedBlockingQueue

#### Config
- **Purpose**: Centralized configuration management
- **Attributes** (all static):
  - `MIN_FUNCTION_COLLECTION_DURATION_MS`: Minimum call duration to log (default: 10)
  - `MAX_DEPTH`: Maximum call stack depth (default: 10)
  - `SAMPLING`: Sampling rate 0.0-1.0 (default: 1.0)
  - `packagesPath`: Path to package configuration file
  - `DEBUG_ENTRY_EXIT`: Enable debug logging
  - `LOG_FILE`: Path to output log file
- **Key Methods**:
  - `shouldSkipShortCalls()`: Returns true if short calls should be filtered
  - `shouldSample()`: Returns true if current call should be sampled
  - `loadFromAgentArgs()`: Parses and loads configuration from agent arguments
  - `parseKv()`: Parses key=value format string

#### Metrics
- **Purpose**: Metrics collection and reporting
- **Attributes**:
  - `maxDepthCounter`: Tracks max depth violations per function
- **Key Methods**:
  - `incrementMaxDepthCounter()`: Increments counter for function
  - `reportMetrics()`: Reports metrics to console
- **Dependencies**: ConcurrentHashMap

#### MetricsExporter
- **Purpose**: Placeholder for future metrics export integration
- **Key Methods**:
  - `export()`: Exports metric (currently prints to console)
- **Note**: Reserved for future integration with Prometheus/StatsD

### Python Dashboard Package

#### Record
- **Purpose**: Data model for parsed APM records (dataclass)
- **Attributes**:
  - `callId`, `parentId`: Call identifiers
  - `fn`: Function name
  - `ts`: Timestamp (epoch milliseconds)
  - `durMs`: Duration in milliseconds
  - `exc`: Exception flag
  - `depth`: Call stack depth
  - `threadId`, `thread`: Thread information
  - `excType`, `excMsg`: Exception details (optional)
- **Key Methods**:
  - `from_json()`: Static method to parse JSON line into Record object
- **Dependencies**: None (dataclass)

#### Tailer
- **Purpose**: File tailing with buffering
- **Attributes**:
  - `path`: Path to log file
  - `max_rows`: Maximum buffer size
  - `buffer`: Deque of Record objects
  - `file`: File handle
- **Key Methods**:
  - `__init__()`: Initializes tailer and opens file
  - `_open()`: Opens file and seeks to end
  - `poll()`: Reads new lines from file and parses records
  - `to_dataframe()`: Converts buffer to pandas DataFrame
- **Dependencies**: Record, pandas, deque

#### AnomalyDetector (Utility Functions)
- **Purpose**: Anomaly detection algorithms
- **Key Functions**:
  - `detect_anomalies_zscore()`: Z-score based detection
  - `detect_anomalies_percentile()`: Percentile-based detection
  - `detect_anomalies_iqr()`: IQR-based detection
  - `detect_anomalies_mad()`: MAD-based detection
  - `classify_anomaly_type()`: Classifies anomaly types
- **Dependencies**: pandas, numpy

#### AIAnalyzer (Utility Function)
- **Purpose**: AI-powered analysis integration
- **Key Functions**:
  - `analyze_anomalies_with_ai()`: Sends anomalies to OpenAI API
- **Dependencies**: OpenAI, pandas

#### KPICalculator (Utility Functions)
- **Purpose**: KPI calculation and leaderboard
- **Key Functions**:
  - `compute_kpis()`: Calculates key performance indicators
  - `leaderboard()`: Generates function performance leaderboard
- **Dependencies**: pandas, numpy

#### TraceBuilder (Utility Function)
- **Purpose**: Call hierarchy graph building
- **Key Functions**:
  - `build_trace()`: Builds parent-child call graph
- **Dependencies**: pandas, defaultdict

#### DataAggregator (Utility Function)
- **Purpose**: Time-based data aggregation
- **Key Functions**:
  - `aggregate_data()`: Aggregates data by time intervals
- **Dependencies**: pandas

## Relationships

### Java Agent Relationships

1. **BasicAgent** → **Config**: Uses Config to load configuration
2. **BasicAgent** → **AsyncExporter**: Starts AsyncExporter
3. **MethodAdvice** → **Config**: Checks sampling and depth limits
4. **MethodAdvice** → **CallContext**: Enters/exits call context
5. **MethodAdvice** → **FunctionLogger**: Logs completed records
6. **CallContext** → **FunctionCallRecord**: Creates and manages records
7. **FunctionLogger** → **AsyncExporter**: Submits records for export
8. **FunctionLogger** → **FunctionCallRecord**: Processes records
9. **AsyncExporter** → **Config**: Reads log file path

### Python Dashboard Relationships

1. **Tailer** → **Record**: Uses Record to parse JSON lines
2. **Record** ↔ **FunctionCallRecord**: Maps to Java FunctionCallRecord structure
3. **AnomalyDetector** → **Record**: Processes Record objects
4. **AIAnalyzer** → **OpenAI**: Uses OpenAI API

### Cross-Language Mapping

- **FunctionCallRecord** (Java) ↔ **Record** (Python): Both represent the same data structure
  - Java serializes to JSON via `toJson()`
  - Python deserializes from JSON via `from_json()`

## Design Patterns

### Singleton Pattern
- **Config**: Static configuration class (no instances)
- **CallContext**: Static methods with ThreadLocal storage
- **FunctionLogger**: Static methods for logging
- **AsyncExporter**: Static methods with singleton-like behavior

### Producer-Consumer Pattern
- **AsyncExporter**: 
  - Producers: Application threads via `submit()`
  - Consumer: Background daemon thread
  - Buffer: LinkedBlockingQueue

### Thread-Local Storage Pattern
- **CallContext**: Uses ThreadLocal to maintain per-thread call stacks

### Factory Pattern
- **FunctionCallRecord**: Created by CallContext.enter()
- **Record**: Created by Record.from_json()

### Strategy Pattern
- **AnomalyDetector**: Multiple detection algorithms (Z-Score, Percentile, IQR, MAD)

## Data Flow Through Classes

1. **Method Call** → MethodAdvice.onEnter()
2. **MethodAdvice** → CallContext.enter() → Creates FunctionCallRecord
3. **Method Execution** (application code)
4. **MethodAdvice.onExit()** → CallContext.exit()
5. **CallContext** → FunctionCallRecord.markCompletion()
6. **CallContext** → FunctionLogger.log()
7. **FunctionLogger** → AsyncExporter.submit()
8. **AsyncExporter** → Writes to file (JSONL)
9. **Tailer** → Reads file → Record.from_json()
10. **Tailer** → to_dataframe() → Pandas DataFrame
11. **DataFrame** → AnomalyDetector, KPICalculator, TraceBuilder
12. **Results** → Visualization (Streamlit)

## External Dependencies

### Java Agent
- **Byte Buddy**: Bytecode instrumentation library
- **java.lang.instrument.Instrumentation**: JVM instrumentation API
- **java.util.concurrent**: Concurrency utilities (LinkedBlockingQueue, ConcurrentHashMap, AtomicLong)
- **java.util**: Collections (Stack, List, Map)

### Python Dashboard
- **streamlit**: Web dashboard framework
- **pandas**: Data manipulation and analysis
- **numpy**: Numerical computing
- **openai**: OpenAI API client
- **plotly**: Interactive visualization
- **collections**: Deque, defaultdict

## Class Statistics

- **Java Classes**: 8 classes
- **Python Classes**: 2 classes (Record, Tailer)
- **Utility Functions**: 10+ functions (not shown as classes in diagram)
- **Total Attributes**: ~50 attributes
- **Total Methods**: ~40 methods

## Notes

1. **Thread Safety**: 
   - CallContext uses ThreadLocal for thread-safe call stack management
   - FunctionLogger and AsyncExporter use concurrent collections
   - FunctionCallRecord uses AtomicLong for ID generation

2. **Performance**:
   - AsyncExporter uses non-blocking queue operations
   - Tailer uses deque for efficient buffer management
   - Config uses volatile for thread-safe configuration

3. **Extensibility**:
   - MetricsExporter is a placeholder for future integrations
   - AnomalyDetector supports multiple algorithms
   - Config supports runtime configuration changes



