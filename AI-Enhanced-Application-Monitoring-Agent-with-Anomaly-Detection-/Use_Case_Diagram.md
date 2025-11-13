# Use Case Diagram - AI-Enhanced APM System

## Overview
This document contains the Use Case Diagram for the AI-Enhanced Application Performance Monitoring system, showing all actors and their interactions with the system.

## Mermaid Use Case Diagram

```mermaid
graph TB
    %% Actors
    Developer[Developer/Admin]
    Admin[System Administrator]
    JavaApp[Java Application]
    OpenAI[OpenAI API]
    
    %% System Boundary
    subgraph System["AI-Enhanced APM System"]
        
        %% Performance Monitoring
        subgraph PM["Performance Monitoring"]
            UC1[Monitor Application Performance]
            UC2[View Real-time Metrics]
            UC3[View Performance KPIs]
            UC4[View Function Leaderboard]
            UC5[View Function Details]
            UC6[View Performance Timeline]
            UC7[View Latency Distribution]
        end
        
        %% Anomaly Detection
        subgraph AD["Anomaly Detection"]
            UC8[Detect Anomalies - Z-Score]
            UC9[Detect Anomalies - Percentile]
            UC10[Detect Anomalies - IQR]
            UC11[Detect Anomalies - MAD]
            UC12[Classify Anomaly Types]
            UC13[View Anomaly Details]
            UC14[View Anomaly Distribution]
            UC15[Adjust Detection Thresholds]
        end
        
        %% Trace Analysis
        subgraph TA["Trace Analysis"]
            UC16[View Call Traces]
            UC17[Explore Call Hierarchy]
            UC18[View Call Tree Visualization]
            UC19[Filter Traces by Root Call]
        end
        
        %% AI Analysis
        subgraph AI["AI Analysis"]
            UC20[Get AI-Powered Insights]
            UC21[Root Cause Analysis]
            UC22[Get Recommendations]
            UC23[Severity Assessment]
            UC24[Pattern Detection]
        end
        
        %% Configuration
        subgraph Config["Configuration"]
            UC25[Configure Agent Settings]
            UC26[Set Sampling Rate]
            UC27[Set Min Duration Threshold]
            UC28[Set Max Call Depth]
            UC29[Configure Package Filter]
            UC30[Set Log File Path]
        end
        
        %% Data Collection
        subgraph DC["Data Collection"]
            UC31[Capture Method Calls]
            UC32[Track Execution Time]
            UC33[Capture Exceptions]
            UC34[Track Call Hierarchy]
            UC35[Filter Short Calls]
            UC36[Sample Method Calls]
            UC37[Export Performance Data]
        end
        
        %% Error Handling
        subgraph EH["Error Handling"]
            UC38[View Error Details]
            UC39[View Error Rate]
            UC40[View Exception Types]
            UC41[Track Error Patterns]
        end
    end
    
    %% Developer/Admin Use Cases
    Developer --> UC1
    Developer --> UC2
    Developer --> UC3
    Developer --> UC4
    Developer --> UC5
    Developer --> UC6
    Developer --> UC7
    Developer --> UC8
    Developer --> UC9
    Developer --> UC10
    Developer --> UC11
    Developer --> UC12
    Developer --> UC13
    Developer --> UC14
    Developer --> UC15
    Developer --> UC16
    Developer --> UC17
    Developer --> UC18
    Developer --> UC19
    Developer --> UC20
    Developer --> UC21
    Developer --> UC22
    Developer --> UC23
    Developer --> UC24
    Developer --> UC38
    Developer --> UC39
    Developer --> UC40
    Developer --> UC41
    
    %% System Administrator Use Cases
    Admin --> UC25
    Admin --> UC26
    Admin --> UC27
    Admin --> UC28
    Admin --> UC29
    Admin --> UC30
    
    %% Java Application Use Cases (passive)
    JavaApp --> UC31
    JavaApp --> UC32
    JavaApp --> UC33
    JavaApp --> UC34
    JavaApp --> UC35
    JavaApp --> UC36
    JavaApp --> UC37
    
    %% OpenAI API Use Cases (passive)
    OpenAI --> UC20
    OpenAI --> UC21
    OpenAI --> UC22
    OpenAI --> UC23
    OpenAI --> UC24
    
    %% Include Relationships
    UC1 -.->|includes| UC2
    UC1 -.->|includes| UC3
    UC1 -.->|includes| UC8
    UC1 -.->|includes| UC16
    
    UC8 -.->|includes| UC12
    UC9 -.->|includes| UC12
    UC10 -.->|includes| UC12
    UC11 -.->|includes| UC12
    
    UC12 -.->|includes| UC13
    UC12 -.->|includes| UC14
    
    UC20 -.->|includes| UC21
    UC20 -.->|includes| UC22
    UC20 -.->|includes| UC23
    UC20 -.->|includes| UC24
    
    UC16 -.->|includes| UC17
    UC17 -.->|includes| UC18
    
    UC31 -.->|includes| UC32
    UC31 -.->|includes| UC33
    UC31 -.->|includes| UC34
    
    %% Extend Relationships
    UC25 -.->|extends| UC26
    UC25 -.->|extends| UC27
    UC25 -.->|extends| UC28
    UC25 -.->|extends| UC29
    UC25 -.->|extends| UC30
    
    UC15 -.->|extends| UC8
    UC15 -.->|extends| UC9
    UC15 -.->|extends| UC10
    UC15 -.->|extends| UC11
    
    %% Styling
    classDef actor fill:#E8F5E9,stroke:#2E7D32,stroke-width:3px
    classDef usecase fill:#E3F2FD,stroke:#1565C0,stroke-width:2px
    classDef package fill:#FFF3E0,stroke:#E65100,stroke-width:2px
    
    class Developer,Admin,JavaApp,OpenAI actor
    class UC1,UC2,UC3,UC4,UC5,UC6,UC7,UC8,UC9,UC10,UC11,UC12,UC13,UC14,UC15,UC16,UC17,UC18,UC19,UC20,UC21,UC22,UC23,UC24,UC25,UC26,UC27,UC28,UC29,UC30,UC31,UC32,UC33,UC34,UC35,UC36,UC37,UC38,UC39,UC40,UC41 usecase
```

## Use Case Descriptions

### Actors

#### 1. Developer/Admin
- **Description**: Primary user of the dashboard who monitors application performance, analyzes anomalies, and views insights
- **Responsibilities**: 
  - View real-time performance metrics
  - Analyze anomalies and performance issues
  - Explore call traces and hierarchies
  - Get AI-powered recommendations
  - View error details and patterns

#### 2. System Administrator
- **Description**: Configures the APM agent settings and system parameters
- **Responsibilities**:
  - Configure agent settings
  - Set sampling rates and thresholds
  - Configure package filters
  - Set log file paths

#### 3. Java Application
- **Description**: The target application being monitored (passive actor)
- **Responsibilities**:
  - Execute methods that are instrumented
  - Generate performance data
  - Trigger data collection

#### 4. OpenAI API
- **Description**: External AI service providing intelligent analysis (passive actor)
- **Responsibilities**:
  - Provide root cause analysis
  - Generate recommendations
  - Assess severity
  - Detect patterns

### Use Case Packages

#### Performance Monitoring
| Use Case | Description | Actor |
|----------|-------------|-------|
| **Monitor Application Performance** | Primary use case for monitoring overall application performance | Developer |
| **View Real-time Metrics** | View live performance metrics updating in real-time | Developer |
| **View Performance KPIs** | View key performance indicators (Total Calls, Errors, P50/P95/P99/Max Latency) | Developer |
| **View Function Leaderboard** | View top functions sorted by P95 latency with detailed statistics | Developer |
| **View Function Details** | View detailed metrics for a specific function | Developer |
| **View Performance Timeline** | View latency timeline charts with anomaly highlighting | Developer |
| **View Latency Distribution** | View histogram of latency distribution per function | Developer |

#### Anomaly Detection
| Use Case | Description | Actor |
|----------|-------------|-------|
| **Detect Anomalies (Z-Score)** | Detect anomalies using statistical z-score method | Developer |
| **Detect Anomalies (Percentile)** | Detect anomalies using percentile-based method | Developer |
| **Detect Anomalies (IQR)** | Detect anomalies using Interquartile Range method | Developer |
| **Detect Anomalies (MAD)** | Detect anomalies using Median Absolute Deviation method | Developer |
| **Classify Anomaly Types** | Automatically classify anomalies (Spike, Degradation, Error, etc.) | Developer |
| **View Anomaly Details** | View detailed table of anomalous calls with types and metrics | Developer |
| **View Anomaly Distribution** | View breakdown of anomalies by type | Developer |
| **Adjust Detection Thresholds** | Configure sensitivity of anomaly detection algorithms | Developer |

#### Trace Analysis
| Use Case | Description | Actor |
|----------|-------------|-------|
| **View Call Traces** | View call trace explorer with hierarchical visualization | Developer |
| **Explore Call Hierarchy** | Explore parent-child relationships in call traces | Developer |
| **View Call Tree Visualization** | View tree structure of method calls | Developer |
| **Filter Traces by Root Call** | Filter and select specific root calls to explore | Developer |

#### AI Analysis
| Use Case | Description | Actor |
|----------|-------------|-------|
| **Get AI-Powered Insights** | Get intelligent analysis from OpenAI | Developer |
| **Root Cause Analysis** | Receive AI-generated root cause analysis for anomalies | Developer |
| **Get Recommendations** | Receive actionable recommendations for performance issues | Developer |
| **Severity Assessment** | Get severity assessment (Low/Medium/High/Critical) | Developer |
| **Pattern Detection** | Identify recurring patterns in performance data | Developer |

#### Configuration
| Use Case | Description | Actor |
|----------|-------------|-------|
| **Configure Agent Settings** | Configure APM agent parameters | Admin |
| **Set Sampling Rate** | Set sampling rate (0.0-1.0) to reduce overhead | Admin |
| **Set Min Duration Threshold** | Set minimum call duration to log (default: 10ms) | Admin |
| **Set Max Call Depth** | Set maximum call stack depth to track (default: 10) | Admin |
| **Configure Package Filter** | Configure which packages to instrument | Admin |
| **Set Log File Path** | Set path for output log file | Admin |

#### Data Collection
| Use Case | Description | Actor |
|----------|-------------|-------|
| **Capture Method Calls** | Automatically capture method invocations | Java Application |
| **Track Execution Time** | Measure and record method execution duration | Java Application |
| **Capture Exceptions** | Capture exception details when methods throw errors | Java Application |
| **Track Call Hierarchy** | Maintain parent-child relationships in call stack | Java Application |
| **Filter Short Calls** | Filter out calls shorter than threshold | Java Application |
| **Sample Method Calls** | Apply sampling rate to reduce overhead | Java Application |
| **Export Performance Data** | Export performance records to JSONL file | Java Application |

#### Error Handling
| Use Case | Description | Actor |
|----------|-------------|-------|
| **View Error Details** | View detailed information about exceptions | Developer |
| **View Error Rate** | View percentage of calls with exceptions | Developer |
| **View Exception Types** | View breakdown of exception types | Developer |
| **Track Error Patterns** | Identify recurring error patterns | Developer |

## Use Case Relationships

### Include Relationships
- **Monitor Application Performance** includes:
  - View Real-time Metrics
  - View Performance KPIs
  - Detect Anomalies
  - View Call Traces

- **Detect Anomalies (all methods)** includes:
  - Classify Anomaly Types

- **Classify Anomaly Types** includes:
  - View Anomaly Details
  - View Anomaly Distribution

- **Get AI-Powered Insights** includes:
  - Root Cause Analysis
  - Get Recommendations
  - Severity Assessment
  - Pattern Detection

- **View Call Traces** includes:
  - Explore Call Hierarchy

- **Explore Call Hierarchy** includes:
  - View Call Tree Visualization

- **Capture Method Calls** includes:
  - Track Execution Time
  - Capture Exceptions
  - Track Call Hierarchy

### Extend Relationships
- **Configure Agent Settings** extends with:
  - Set Sampling Rate
  - Set Min Duration Threshold
  - Set Max Call Depth
  - Configure Package Filter
  - Set Log File Path

- **Adjust Detection Thresholds** extends:
  - Detect Anomalies (Z-Score)
  - Detect Anomalies (Percentile)
  - Detect Anomalies (IQR)
  - Detect Anomalies (MAD)

## Use Case Scenarios

### Primary Scenario: Monitor Application Performance

1. **Precondition**: APM agent is attached to Java application, dashboard is running
2. **Main Flow**:
   1. Developer opens dashboard
   2. System displays real-time metrics (UC2)
   3. System calculates and displays KPIs (UC3)
   4. System detects anomalies (UC8-UC11)
   5. System classifies anomalies (UC12)
   6. System displays call traces (UC16)
   7. Developer views performance timeline (UC6)
   8. Developer explores anomalies (UC13)
   9. Developer requests AI analysis (UC20)
   10. System provides insights (UC21-UC24)
3. **Postcondition**: Developer has comprehensive view of application performance

### Scenario: Configure Agent

1. **Precondition**: System Administrator has access to agent configuration
2. **Main Flow**:
   1. Admin configures agent settings (UC25)
   2. Admin sets sampling rate (UC26)
   3. Admin sets min duration threshold (UC27)
   4. Admin sets max call depth (UC28)
   5. Admin configures package filter (UC29)
   6. Admin sets log file path (UC30)
3. **Postcondition**: Agent is configured and ready to monitor

### Scenario: Detect and Analyze Anomaly

1. **Precondition**: Application is running with agent attached
2. **Main Flow**:
   1. System captures method calls (UC31)
   2. System detects anomaly using selected method (UC8-UC11)
   3. System classifies anomaly type (UC12)
   4. Developer views anomaly details (UC13)
   5. Developer adjusts thresholds if needed (UC15)
   6. Developer requests AI analysis (UC20)
   7. OpenAI provides root cause analysis (UC21)
   8. OpenAI provides recommendations (UC22)
   9. System displays insights to developer
3. **Postcondition**: Developer understands anomaly and has recommendations

## System Requirements

### Functional Requirements
- System must capture method calls in real-time
- System must detect anomalies using multiple algorithms
- System must provide real-time visualization
- System must support AI-powered analysis
- System must allow configuration of detection thresholds
- System must track call hierarchies
- System must filter short calls to reduce noise
- System must support sampling to reduce overhead

### Non-Functional Requirements
- **Performance**: Agent overhead < 5% CPU, Dashboard refresh rate 0.5-5.0s
- **Scalability**: Support 10,000+ calls/second, 100K-1M records in memory
- **Reliability**: Asynchronous export prevents blocking, shutdown hooks ensure data flush
- **Usability**: Real-time updates, intuitive dashboard interface
- **Security**: Local file access only, secure API key management

## Dependencies

### External Dependencies
- **OpenAI API**: Required for AI analysis features (optional)
- **Java Application**: Target application to be monitored
- **Streamlit**: Dashboard framework
- **Byte Buddy**: Bytecode instrumentation library

### Internal Dependencies
- Anomaly Detection depends on Performance Data Collection
- AI Analysis depends on Anomaly Detection
- Visualization depends on all data collection and analysis components
- Configuration affects all data collection components



