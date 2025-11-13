# Data Flow Diagram - AI-Enhanced APM System

## Overview
This document contains the Data Flow Diagram (DFD) for the AI-Enhanced Application Performance Monitoring system, showing how data flows through the system from application execution to visualization and AI analysis.

## Mermaid DFD Diagram

```mermaid
flowchart TB
    %% External Entities
    App[Java Application<br/>Target App]
    User[User<br/>Developer/Admin]
    OpenAI[OpenAI API<br/>External Service]
    
    %% APM Agent Package
    subgraph Agent["APM Java Agent"]
        BasicAgent[BasicAgent<br/>Entry Point]
        ByteBuddy[Byte Buddy<br/>Instrumentation]
        MethodAdvice[MethodAdvice<br/>Interception]
        CallContext[CallContext<br/>Thread-Local Stack]
        FunctionRecord[FunctionCallRecord<br/>Data Structure]
        FunctionLogger[FunctionLogger<br/>Logging Logic]
        AsyncExporter[AsyncExporter<br/>Async Writer]
        Config[Config<br/>Configuration]
    end
    
    %% Data Store
    LogFile[(Log File<br/>apm.jsonl)]
    
    %% Dashboard Package
    subgraph Dashboard["Python Dashboard"]
        Tailer[Tailer<br/>File Reader]
        Parser[Record Parser<br/>JSON Parser]
        DataFrame[DataFrame Manager<br/>Pandas]
        KPI[KPI Calculator<br/>Metrics]
        AnomalyDetector[Anomaly Detector<br/>Z-Score/Percentile/IQR/MAD]
        Classifier[Anomaly Classifier<br/>Type Classification]
        TraceBuilder[Trace Builder<br/>Call Hierarchy]
        AIAnalyzer[AI Analyzer<br/>OpenAI Integration]
        Visualization[Visualization<br/>Plotly/Charts]
    end
    
    %% Application to Agent Flow
    App -->|1. Application Start<br/>-javaagent| BasicAgent
    BasicAgent -->|2. Load Config| Config
    Config -->|3. Setup| ByteBuddy
    ByteBuddy -->|4. Inject Advice| MethodAdvice
    
    %% Method Execution Flow
    App -->|5. Method Call| MethodAdvice
    MethodAdvice -->|6. Enter Method| CallContext
    CallContext -->|7. Create Record| FunctionRecord
    FunctionRecord -->|8. Store in Stack| CallContext
    
    %% Method Exit Flow
    App -->|9. Method Exit| MethodAdvice
    MethodAdvice -->|10. Exit Method| CallContext
    CallContext -->|11. Mark Completion| FunctionRecord
    FunctionRecord -->|12. Submit Record| FunctionLogger
    
    %% Filtering and Export
    FunctionLogger -->|13. Filter Short Calls| FunctionLogger
    FunctionLogger -->|14. Submit to Queue| AsyncExporter
    AsyncExporter -->|15. Write JSONL| LogFile
    
    %% Dashboard File Reading
    LogFile -->|16. Tail File| Tailer
    Tailer -->|17. Parse JSON| Parser
    Parser -->|18. Convert to DF| DataFrame
    DataFrame -->|19. Buffer Management| DataFrame
    
    %% Dashboard Processing
    DataFrame -->|20. Calculate KPIs| KPI
    KPI -->|21. Display Metrics| Visualization
    DataFrame -->|22. Detect Anomalies| AnomalyDetector
    AnomalyDetector -->|23. Classify Type| Classifier
    Classifier -->|24. Display Anomalies| Visualization
    DataFrame -->|25. Build Graph| TraceBuilder
    TraceBuilder -->|26. Display Trace| Visualization
    DataFrame -->|27. Prepare Data| AIAnalyzer
    AIAnalyzer -->|28. Send Request| OpenAI
    OpenAI -->|29. Return Analysis| AIAnalyzer
    AIAnalyzer -->|30. Display Insights| Visualization
    
    %% User Interactions
    User -->|31. View Dashboard| Visualization
    User -->|32. Configure Agent| Config
    User -->|33. Adjust Thresholds| AnomalyDetector
    
    %% Configuration Flow
    Config -->|34. Sampling| MethodAdvice
    Config -->|35. Max Depth| CallContext
    Config -->|36. Min Duration| FunctionLogger
    Config -->|37. Log Path| AsyncExporter
    
    %% Styling
    classDef external fill:#E1F5FF,stroke:#01579B,stroke-width:2px
    classDef agent fill:#E8F5E9,stroke:#2E7D32,stroke-width:2px
    classDef dashboard fill:#FFF3E0,stroke:#E65100,stroke-width:2px
    classDef datastore fill:#FCE4EC,stroke:#880E4F,stroke-width:2px
    
    class App,User,OpenAI external
    class BasicAgent,ByteBuddy,MethodAdvice,CallContext,FunctionRecord,FunctionLogger,AsyncExporter,Config agent
    class Tailer,Parser,DataFrame,KPI,AnomalyDetector,Classifier,TraceBuilder,AIAnalyzer,Visualization dashboard
    class LogFile datastore
```

## Data Flow Description

### Level 0: Context Diagram

**External Entities:**
- **Java Application**: The target application being monitored
- **User**: Developer/Admin viewing the dashboard
- **OpenAI API**: External AI service for analysis

**Main Processes:**
- **APM Java Agent**: Captures and exports performance data
- **Python Dashboard**: Processes, analyzes, and visualizes data

**Data Stores:**
- **Log File (apm.jsonl)**: Persistent storage for performance records

### Level 1: Detailed Data Flows

#### 1. Instrumentation Flow (Steps 1-4)
- Application starts with Java agent
- Agent loads configuration
- Byte Buddy sets up bytecode instrumentation
- Method advice is injected into target methods

#### 2. Method Execution Capture (Steps 5-8)
- Method calls are intercepted
- Call context tracks entry
- Function call record is created
- Record stored in thread-local stack

#### 3. Method Exit Processing (Steps 9-12)
- Method exit is intercepted
- Call context calculates duration
- Record is marked as complete
- Record submitted to logger

#### 4. Data Export (Steps 13-15)
- Short calls are filtered
- Records queued for async export
- Records written to JSONL file

#### 5. Dashboard Data Ingestion (Steps 16-19)
- Log file is tailed for new records
- JSON lines are parsed
- Records converted to pandas DataFrame
- Buffer management prevents memory overflow

#### 6. Metrics Calculation (Steps 20-21)
- KPIs calculated from DataFrame
- Metrics displayed in dashboard

#### 7. Anomaly Detection (Steps 22-24)
- Multiple algorithms detect anomalies
- Anomalies classified by type
- Results visualized in dashboard

#### 8. Trace Analysis (Steps 25-26)
- Call hierarchy graph built
- Trace tree displayed

#### 9. AI Analysis (Steps 27-30)
- Anomaly data prepared
- Sent to OpenAI API
- Analysis received
- Insights displayed

#### 10. User Interactions (Steps 31-33)
- User views dashboard
- User configures agent
- User adjusts detection thresholds

## Data Formats

### JSONL Record Format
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

### Anomaly Detection Methods
- **Z-Score**: Statistical outlier detection using rolling mean and standard deviation
- **Percentile**: Flags values above percentile threshold (default P95)
- **IQR**: Interquartile Range method for robust outlier detection
- **MAD**: Median Absolute Deviation for non-normal distributions

### AI Analysis Output
- Root Cause Analysis
- Severity Assessment (Low/Medium/High/Critical)
- Recommendations (actionable items)
- Pattern Detection
- Risk Assessment

## Data Flow Characteristics

### Asynchronous Processing
- **AsyncExporter**: Non-blocking queue-based export (10,000 capacity)
- **Background Thread**: Daemon thread for file I/O
- **Shutdown Hook**: Ensures data flush on application exit

### Real-Time Processing
- **File Tailing**: Efficient log file monitoring
- **Auto-Refresh**: Configurable refresh rate (0.5-5.0 seconds)
- **Live Updates**: Dashboard updates in real-time

### Data Filtering
- **Sampling**: Configurable sampling rate (0.0-1.0)
- **Duration Filter**: Skip calls shorter than threshold (default 10ms)
- **Depth Limit**: Maximum call stack depth (default 10)
- **Package Filter**: Only instrument specified packages

### Memory Management
- **Buffer Limits**: Configurable max rows (10K-1M records)
- **Queue Capacity**: 10,000 records in AsyncExporter
- **Drop Policy**: Prevents blocking when queue is full

## Performance Considerations

### Agent Overhead
- **Sampling 100%**: ~2-5% CPU overhead
- **Sampling 10%**: ~0.5-1% CPU overhead
- **Memory**: ~10-50MB additional heap

### Dashboard Performance
- **CPU**: Moderate (pandas/plotly processing)
- **Memory**: Configurable (10K-1M records)
- **I/O**: Efficient file tailing

### Scalability
- **Agent Throughput**: 10,000+ calls/second
- **Dashboard Records**: 100K-1M records in memory
- **Concurrent Users**: Streamlit handles multiple sessions



