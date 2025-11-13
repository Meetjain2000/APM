# Sequence Diagram - AI-Enhanced APM System

## Overview
This document contains Sequence Diagrams for the AI-Enhanced Application Performance Monitoring system, showing the interaction sequences between components for key scenarios.

## Scenario 1: Agent Initialization

```mermaid
sequenceDiagram
    participant JVM
    participant BasicAgent
    participant Config
    participant AsyncExporter
    participant ByteBuddy
    participant Instrumentation

    JVM->>BasicAgent: premain(agentArgs, inst)
    activate BasicAgent
    
    BasicAgent->>Config: loadFromAgentArgs(agentArgs)
    activate Config
    Config->>Config: parseKv(agentArgs)
    Config->>Config: Set MIN_DURATION, MAX_DEPTH, SAMPLING
    deactivate Config
    
    BasicAgent->>AsyncExporter: startIfNeeded()
    activate AsyncExporter
    AsyncExporter->>AsyncExporter: Check LOG_FILE
    AsyncExporter->>AsyncExporter: Start background thread
    AsyncExporter->>AsyncExporter: Register shutdown hook
    deactivate AsyncExporter
    
    BasicAgent->>BasicAgent: loadPackages(packagesPath)
    BasicAgent->>ByteBuddy: Create AgentBuilder
    activate ByteBuddy
    ByteBuddy->>ByteBuddy: Configure package matchers
    ByteBuddy->>ByteBuddy: Ignore system classes
    ByteBuddy->>Instrumentation: installOn(inst)
    activate Instrumentation
    Instrumentation->>Instrumentation: Register transformation rules
    deactivate Instrumentation
    deactivate ByteBuddy
    
    BasicAgent->>JVM: Agent ready
    deactivate BasicAgent
    
    Note over AsyncExporter: Background thread starts<br/>and waits for records
```

## Scenario 2: Method Execution Capture

```mermaid
sequenceDiagram
    participant App as Java Application
    participant Advice as MethodAdvice
    participant Config
    participant Context as CallContext
    participant Record as FunctionCallRecord
    participant Logger as FunctionLogger
    participant Exporter as AsyncExporter
    participant LogFile

    rect rgb(240, 248, 255)
        Note over App, LogFile: Method Entry
        App->>Advice: Method Call (Intercepted)
        activate Advice
        
        Advice->>Config: shouldSample()
        Config-->>Advice: true/false
        
        alt Sampling = false
            Advice-->>App: Skip (return -1)
            deactivate Advice
        else Sampling = true
            Advice->>Context: getDepth()
            Context-->>Advice: depth
            
            Advice->>Config: MAX_DEPTH
            Config-->>Advice: maxDepth value
            
            alt Depth >= MAX_DEPTH
                Advice->>Logger: incrementMaxDepthCounter()
                Logger->>Logger: Update counter
                Advice-->>App: Skip (return -1)
                deactivate Advice
            else Depth < MAX_DEPTH
                Advice->>Context: enter(functionName)
                activate Context
                Context->>Context: Get thread-local stack
                Context->>Context: Get parent callId
                Context->>Record: new FunctionCallRecord(...)
                activate Record
                Record->>Record: Generate callId (AtomicLong)
                Record->>Record: Record startNanos, startEpochMs
                Record-->>Context: record
                deactivate Record
                Context->>Context: Push record to stack
                Context-->>Advice: callId
                deactivate Context
                Advice-->>App: callId
                deactivate Advice
            end
        end
    end
    
    rect rgb(255, 250, 240)
        Note over App: Method Execution
        App->>App: Execute method body
        Note right of App: Actual application code<br/>executes here
    end
    
    rect rgb(240, 255, 240)
        Note over App, LogFile: Method Exit
        App->>Advice: Method Exit (with/without exception)
        activate Advice
        
        alt callId == -1
            Advice-->>App: Skip processing
            deactivate Advice
        else callId != -1
            Advice->>Context: exit(throwable)
            activate Context
            Context->>Context: Pop record from stack
            Context->>Record: markCompletion(throwable)
            activate Record
            Record->>Record: Calculate durationMs
            alt Exception thrown
                Record->>Record: Set exceptionThrown = true
                Record->>Record: Set exceptionType, exceptionMessage
            else No exception
                Record->>Record: Set exceptionThrown = false
            end
            Record-->>Context: completed record
            deactivate Record
            Context->>Logger: log(record)
            activate Logger
            Context-->>Advice: done
            deactivate Context
            
            Logger->>Config: MIN_FUNCTION_COLLECTION_DURATION_MS
            Config-->>Logger: minDuration
            
            alt durationMs < minDuration
                Logger->>Logger: incrementShortCallCounter()
                Logger-->>Advice: filtered
                deactivate Logger
            else durationMs >= minDuration
                Logger->>Record: toJson()
                activate Record
                Record->>Record: Generate JSON string
                Record-->>Logger: jsonLine
                deactivate Record
                
                Logger->>Config: LOG_FILE
                Config-->>Logger: logFilePath
                
                alt LOG_FILE is set
                    Logger->>Exporter: submit(jsonLine)
                    activate Exporter
                    Exporter->>Exporter: queue.offer(jsonLine)
                    alt Queue full
                        Exporter->>Exporter: Increment droppedOffers
                        Exporter-->>Logger: dropped
                    else Queue has space
                        Exporter-->>Logger: queued
                    end
                    deactivate Exporter
                else LOG_FILE not set
                    Logger->>Logger: System.out.println(jsonLine)
                end
                Logger-->>Advice: logged
                deactivate Logger
            end
            Advice-->>App: done
            deactivate Advice
        end
    end
```

## Scenario 3: Async Export Flow

```mermaid
sequenceDiagram
    participant AppThread as Application Thread
    participant Exporter as AsyncExporter
    participant Queue
    participant BgThread as Background Thread
    participant LogFile

    rect rgb(240, 248, 255)
        Note over AppThread, LogFile: Record Submission
        AppThread->>Exporter: submit(jsonLine)
        activate Exporter
        Exporter->>Queue: offer(jsonLine)
        activate Queue
        alt Queue has capacity
            Queue-->>Exporter: true (queued)
        else Queue is full
            Queue-->>Exporter: false (full)
            Exporter->>Exporter: Increment droppedOffers
        end
        deactivate Queue
        Exporter-->>AppThread: done (non-blocking)
        deactivate Exporter
    end
    
    rect rgb(255, 250, 240)
        Note over BgThread, LogFile: Background Processing
        loop Continuously
            BgThread->>Queue: take()
            activate Queue
            Queue-->>BgThread: jsonLine (blocks until available)
            deactivate Queue
            activate BgThread
            BgThread->>LogFile: write(jsonLine + "\n")
            activate LogFile
            LogFile->>LogFile: Append to file
            LogFile-->>BgThread: written
            deactivate LogFile
            BgThread->>BgThread: Increment linesWritten
            BgThread->>LogFile: flush()
            activate LogFile
            LogFile-->>BgThread: flushed
            deactivate LogFile
            deactivate BgThread
        end
    end
    
    rect rgb(255, 240, 240)
        Note over BgThread, LogFile: Shutdown
        Note over BgThread, LogFile: Shutdown hook triggered<br/>on application exit
        BgThread->>Queue: poll() (all remaining)
        activate Queue
        loop Until queue empty
            Queue-->>BgThread: jsonLine or null
            alt jsonLine != null
                BgThread->>LogFile: write(jsonLine + "\n")
                activate LogFile
                LogFile-->>BgThread: written
                deactivate LogFile
            end
        end
        deactivate Queue
        BgThread->>LogFile: flush()
        activate LogFile
        LogFile-->>BgThread: flushed
        deactivate LogFile
    end
```

## Scenario 4: Dashboard Data Processing

```mermaid
sequenceDiagram
    participant User
    participant Streamlit
    participant Tailer
    participant LogFile
    participant Record
    participant DataFrame
    participant KPI as KPICalculator
    participant Detector as AnomalyDetector
    participant Classifier
    participant Viz as Visualization

    rect rgb(240, 248, 255)
        Note over User, Viz: Initialization
        User->>Streamlit: Start dashboard
        activate Streamlit
        Streamlit->>Tailer: __init__(logPath, max_rows)
        activate Tailer
        Tailer->>LogFile: open(path, "r")
        activate LogFile
        LogFile-->>Tailer: file handle
        deactivate LogFile
        Tailer->>Tailer: seek(0, SEEK_END)
        Tailer-->>Streamlit: tailer ready
        deactivate Tailer
    end
    
    rect rgb(255, 250, 240)
        Note over User, Viz: Data Polling Loop
        loop Every refresh_sec seconds
            Streamlit->>Tailer: poll(max_read=1000)
            activate Tailer
            Tailer->>LogFile: readline()
            activate LogFile
            loop For each new line
                LogFile-->>Tailer: line
                Tailer->>Record: from_json(line)
                activate Record
                alt Valid JSON
                    Record->>Record: Parse JSON fields
                    Record-->>Tailer: Record object
                else Invalid JSON
                    Record-->>Tailer: None (skip)
                end
                deactivate Record
                
                alt Record is valid
                    Tailer->>Tailer: buffer.append(record)
                    Note right of Tailer: Deque automatically<br/>manages max_rows limit
                end
            end
            LogFile-->>Tailer: no more lines
            deactivate LogFile
            Tailer-->>Streamlit: count of new records
            deactivate Tailer
            
            Note over Streamlit, DataFrame: Convert to DataFrame
            Streamlit->>Tailer: to_dataframe()
            activate Tailer
            Tailer->>Tailer: Convert buffer to list
            Tailer->>DataFrame: DataFrame(rows)
            activate DataFrame
            DataFrame->>DataFrame: Parse timestamps
            DataFrame-->>Tailer: df
            deactivate DataFrame
            Tailer-->>Streamlit: df
            deactivate Tailer
            
            Note over Streamlit, Viz: Calculate KPIs
            Streamlit->>KPI: compute_kpis(df)
            activate KPI
            KPI->>DataFrame: len(df), df["exc"].sum()
            activate DataFrame
            DataFrame-->>KPI: calls, errors
            deactivate DataFrame
            KPI->>DataFrame: df["durMs"].mean(), percentile()
            activate DataFrame
            DataFrame-->>KPI: avg, p50, p95, p99, max
            deactivate DataFrame
            KPI-->>Streamlit: kpi_dict
            deactivate KPI
            
            Streamlit->>Viz: Display KPIs
            activate Viz
            Viz-->>User: Metrics displayed
            deactivate Viz
            
            Note over Streamlit, Viz: Anomaly Detection
            Streamlit->>Detector: detect_anomalies_zscore(df, fn, window, z_thresh)
            activate Detector
            Detector->>DataFrame: Filter by function name
            activate DataFrame
            DataFrame-->>Detector: function_df
            deactivate DataFrame
            Detector->>Detector: Calculate rolling mean/std
            Detector->>Detector: Calculate z-scores
            Detector->>Detector: Flag anomalies (|z| >= threshold)
            Detector-->>Streamlit: anomaly_df
            deactivate Detector
            
            Streamlit->>Classifier: classify_anomaly_type(anomaly_row, historical, fn)
            activate Classifier
            Classifier->>DataFrame: Get historical data
            activate DataFrame
            DataFrame-->>Classifier: historical_df
            deactivate DataFrame
            Classifier->>Classifier: Calculate percentiles
            Classifier->>Classifier: Determine anomaly type
            Classifier-->>Streamlit: anomaly_type
            deactivate Classifier
            
            Streamlit->>Viz: Display anomalies
            activate Viz
            Viz-->>User: Anomaly charts and table
            deactivate Viz
            
            Note over Streamlit, Viz: Leaderboard
            Streamlit->>KPI: leaderboard(df, limit=20)
            activate KPI
            KPI->>DataFrame: groupby("fn").agg(...)
            activate DataFrame
            DataFrame-->>KPI: grouped_df
            deactivate DataFrame
            KPI->>KPI: Sort by P95, head(limit)
            KPI-->>Streamlit: leaderboard_df
            deactivate KPI
            
            Streamlit->>Viz: Display leaderboard
            activate Viz
            Viz-->>User: Function performance table
            deactivate Viz
        end
    end
```

## Scenario 5: AI Analysis Flow

```mermaid
sequenceDiagram
    participant User
    participant Streamlit
    participant AI as AIAnalyzer
    participant DataFrame
    participant OpenAI

    User->>Streamlit: Click "Analyze with AI"
    activate Streamlit
    
    Streamlit->>Streamlit: Get anomalies from DataFrame
    activate DataFrame
    DataFrame-->>Streamlit: anomalies_df
    deactivate DataFrame
    
    Streamlit->>Streamlit: Prepare summary data
    Note right of Streamlit: - Total anomalies<br/>- Functions affected<br/>- Average/max duration<br/>- Error count<br/>- Time range
    Streamlit->>Streamlit: Get top 10 anomalies
    
    Streamlit->>AI: analyze_anomalies_with_ai(anomalies_df, api_key, model)
    activate AI
    
    AI->>AI: Prepare summary
    AI->>AI: Format top anomalies as JSON
    
    AI->>OpenAI: chat.completions.create()
    activate OpenAI
    Note right of OpenAI: Model: gpt-4o-mini<br/>Prompt: APM analysis request<br/>with anomaly summary
    OpenAI->>OpenAI: Process request
    OpenAI->>OpenAI: Generate analysis
    OpenAI-->>AI: response (JSON)
    deactivate OpenAI
    
    AI->>AI: Parse JSON response
    alt Valid JSON
        AI->>AI: Extract fields
        Note right of AI: - root_cause<br/>- severity<br/>- recommendations<br/>- patterns<br/>- risk_assessment
    else Invalid JSON
        AI->>AI: Return raw text
    end
    
    AI-->>Streamlit: analysis_dict
    deactivate AI
    
    Streamlit->>Streamlit: Display analysis
    Streamlit->>Streamlit: Show root cause
    Streamlit->>Streamlit: Show severity
    Streamlit->>Streamlit: Show recommendations
    Streamlit->>Streamlit: Show patterns
    Streamlit->>Streamlit: Show risk assessment
    
    Streamlit-->>User: AI insights displayed
    deactivate Streamlit
```

## Scenario 6: Complete System Flow (Simplified)

```mermaid
sequenceDiagram
    participant App as Java Application
    participant Agent
    participant Log as Log File
    participant Dash as Dashboard
    participant User

    rect rgb(240, 248, 255)
        Note over App, User: Setup Phase
        App->>Agent: Start with -javaagent
        activate Agent
        Agent->>Agent: Initialize
        Agent->>Log: Create log file
        deactivate Agent
    end
    
    rect rgb(255, 250, 240)
        Note over App, User: Monitoring Phase
        loop For each method call
            App->>Agent: Method call intercepted
            activate Agent
            Agent->>Agent: Capture metrics
            Agent->>Log: Write JSONL record
            deactivate Agent
        end
    end
    
    rect rgb(240, 255, 240)
        Note over App, User: Analysis Phase
        loop Every refresh interval
            Dash->>Log: Tail log file
            activate Log
            Log-->>Dash: New records
            deactivate Log
            
            Dash->>Dash: Parse & process
            Dash->>Dash: Detect anomalies
            Dash->>Dash: Calculate KPIs
            Dash->>User: Display dashboard
        end
    end
    
    rect rgb(255, 240, 240)
        Note over App, User: AI Analysis
        User->>Dash: Request AI analysis
        activate Dash
        Dash->>Dash: Prepare anomaly data
        Dash->>Dash: Call OpenAI API
        Dash->>User: Display insights
        deactivate Dash
    end
```

## Sequence Diagram Descriptions

### Scenario 1: Agent Initialization
Shows the complete initialization sequence when the Java agent is loaded:
- JVM calls `premain()` method
- Configuration is loaded from agent arguments
- AsyncExporter background thread is started
- Byte Buddy instrumentation is set up
- Agent is ready to intercept method calls

### Scenario 2: Method Execution Capture
Detailed sequence of capturing a single method execution:
- **Method Entry**: Sampling check, depth validation, record creation
- **Method Execution**: Actual application code runs
- **Method Exit**: Duration calculation, exception capture, logging

### Scenario 3: Async Export Flow
Shows the asynchronous export mechanism:
- **Record Submission**: Non-blocking queue offer
- **Background Processing**: Continuous file writing loop
- **Shutdown**: Graceful flush of remaining records

### Scenario 4: Dashboard Data Processing
Complete dashboard processing cycle:
- **Initialization**: Tailer setup
- **Data Polling**: File tailing and parsing
- **DataFrame Conversion**: Buffer to DataFrame
- **KPI Calculation**: Metrics computation
- **Anomaly Detection**: Z-score detection and classification
- **Visualization**: Display results to user

### Scenario 5: AI Analysis Flow
AI-powered analysis:
- User triggers analysis request
- Anomaly data is prepared
- OpenAI API is called
- Response is parsed and displayed

### Scenario 6: Complete System Flow
High-level overview of the entire system:
- Setup phase
- Monitoring phase
- Analysis phase
- AI analysis phase

## Key Interactions

### Synchronous Operations
- Method interception (MethodAdvice)
- Configuration access (Config)
- Call context management (CallContext)
- Record creation (FunctionCallRecord)

### Asynchronous Operations
- File writing (AsyncExporter background thread)
- Dashboard polling (Streamlit refresh loop)
- AI API calls (OpenAI integration)

### Non-Blocking Operations
- Queue submission (AsyncExporter.submit())
- File tailing (Tailer.poll())

## Performance Considerations

1. **Agent Overhead**: Method interception adds minimal overhead due to:
   - Sampling support
   - Short call filtering
   - Non-blocking export

2. **Dashboard Performance**: 
   - Efficient file tailing
   - Buffer management (max_rows limit)
   - Configurable refresh rate

3. **Scalability**:
   - Queue-based buffering prevents blocking
   - Thread-local storage for call context
   - Deque for efficient buffer management

## Error Handling

### Agent Errors
- Queue full: Records are dropped, counter incremented
- File I/O errors: Logged to stderr, health stats updated
- Configuration errors: Default values used

### Dashboard Errors
- File not found: Warning displayed, waits for file
- Parse errors: Invalid records skipped
- OpenAI errors: Detailed error messages, graceful degradation

## Timing Characteristics

- **Method Interception**: < 1ms overhead per call
- **Queue Submission**: < 0.1ms (non-blocking)
- **File Write**: Asynchronous, doesn't block application
- **Dashboard Refresh**: Configurable (0.5-5.0 seconds)
- **AI Analysis**: 2-10 seconds (depends on OpenAI API)



