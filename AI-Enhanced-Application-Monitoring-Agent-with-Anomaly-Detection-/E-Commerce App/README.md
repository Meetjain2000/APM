# Test Java Application for APM Agent

This project contains test applications to demonstrate the APM Java Agent capabilities.

## Applications

### 1. ECommerceApp
A comprehensive e-commerce application simulator that demonstrates:
- **Multiple API endpoints** (browse, view, cart, checkout, admin)
- **Database operations** with various query patterns
- **Cache layer** (cache hits/misses)
- **External service calls** (payment, recommendations, email)
- **Background job processing**
- **Various performance patterns** (fast, slow, spikes)
- **Error scenarios** (not found, validation, payment failures)

**Run:**
```bash
java -javaagent:../APMJavaAgent/target/APMJavaAgent-1.0-SNAPSHOT-shaded.jar=minMs=10,maxDepth=15,sampling=1.0,debug=false,logFile=C:/temp/apm.jsonl \
  -cp target/classes org.example.ECommerceApp
```

### 2. InteractiveECommerceApp
Same as ECommerceApp but with an HTTP server interface for interactive testing.

**Run:**
```bash
java -javaagent:../APMJavaAgent/target/APMJavaAgent-1.0-SNAPSHOT-shaded.jar=minMs=10,maxDepth=15,sampling=1.0,debug=false,logFile=C:/temp/apm.jsonl \
  -cp target/classes org.example.InteractiveECommerceApp [port]
```

**Default port:** 8080

**Endpoints:**
- `GET /api/products` - Browse products (fast)
- `GET /api/products/{id}` - View product details (medium)
- `POST /api/cart/add?productId=X&quantity=Y` - Add to cart
- `POST /api/checkout?userId=user1` - Checkout (slow, complex)
- `GET /api/admin/report` - Admin report (very slow)
- `GET /api/stress?requests=100` - Trigger stress test
- `GET /api/spike` - Trigger performance spike
- `GET /api/error` - Trigger error scenarios
- `GET /health` - Health check

**Example requests:**
```bash
# Browse products
curl http://localhost:8080/api/products

# View product
curl http://localhost:8080/api/products/42

# Add to cart
curl -X POST "http://localhost:8080/api/cart/add?productId=42&quantity=2"

# Checkout
curl -X POST "http://localhost:8080/api/checkout?userId=user1"

# Trigger stress test
curl http://localhost:8080/api/stress?requests=50

# Trigger spike
curl http://localhost:8080/api/spike

# Trigger errors
curl http://localhost:8080/api/error
```

### 3. SpikyTestApp
Original simple test app with basic performance patterns.

## Building

```bash
mvn clean compile
```

## What to Monitor in Dashboard

When running these applications, watch for:

1. **Performance Patterns:**
   - Fast endpoints (browse products) vs slow (checkout, admin)
   - Cache hits (fast) vs cache misses (slower)
   - Database query patterns
   - External service latencies

2. **Anomalies:**
   - Performance spikes (use `/api/spike`)
   - Slow queries (admin reports)
   - External service timeouts

3. **Error Scenarios:**
   - Not found errors
   - Payment failures
   - Validation errors
   - External service failures

4. **Call Hierarchies:**
   - Deep nesting in checkout flow
   - Service → Database → Cache patterns
   - Background job processing

5. **Thread Analysis:**
   - Multiple concurrent requests
   - Background job threads
   - HTTP server threads

## Tips

- Start the APM Dashboard first, then run the test app
- Use InteractiveECommerceApp for manual testing and exploration
- Use ECommerceApp for continuous load testing
- Trigger different scenarios to see how the dashboard responds
- Watch the anomaly detection catch performance spikes
- Observe the call tree visualization for complex flows

