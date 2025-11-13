package org.example;

import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

/**
 * E-Commerce Application Simulator
 * 
 * Simulates a realistic e-commerce application with:
 * - REST API endpoints (simulated)
 * - Database operations
 * - Cache layer
 * - Background job processing
 * - External service calls
 * - Various performance patterns and error scenarios
 */
public class ECommerceApp {
    
    private static final Random RND = new Random();
    static final AtomicInteger requestCounter = new AtomicInteger(0);
    private static final AtomicLong totalRevenue = new AtomicLong(0);
    
    // Simulated data stores
    private static final Map<String, Product> productCache = new ConcurrentHashMap<>();
    private static final Map<Long, Order> orderDatabase = new ConcurrentHashMap<>();
    private static final Map<String, User> userDatabase = new ConcurrentHashMap<>();
    
    // Background job queue
    private static final BlockingQueue<Job> jobQueue = new LinkedBlockingQueue<>();
    private static volatile boolean running = true;
    
    public static void main(String[] args) throws InterruptedException {
        System.out.println("╔════════════════════════════════════════════════════════╗");
        System.out.println("║   E-Commerce Application Simulator                    ║");
        System.out.println("║   APM Agent Test Application                          ║");
        System.out.println("╚════════════════════════════════════════════════════════╝");
        System.out.println();
        System.out.println("Starting application...");
        System.out.println("Monitor this app with the APM Dashboard!");
        System.out.println();
        
        // Initialize data
        initializeData();
        
        // Start background job processor
        ExecutorService executor = Executors.newFixedThreadPool(5);
        executor.submit(new BackgroundJobProcessor());
        executor.submit(new MetricsReporter());
        
        // Simulate incoming HTTP requests
        System.out.println("Simulating incoming requests...");
        System.out.println("Press Ctrl+C to stop.");
        System.out.println();
        
        int requestId = 0;
        while (running) {
            // Simulate different types of requests
            int requestType = RND.nextInt(100);
            
            if (requestType < 40) {
                // 40% - Browse products (fast)
                handleBrowseProducts(requestId++);
            } else if (requestType < 65) {
                // 25% - View product details (medium)
                handleViewProduct(requestId++, RND.nextInt(1000));
            } else if (requestType < 85) {
                // 20% - Add to cart (medium-fast)
                handleAddToCart(requestId++, RND.nextInt(1000), RND.nextInt(5) + 1);
            } else if (requestType < 95) {
                // 10% - Checkout (slow, complex)
                handleCheckout(requestId++, "user" + RND.nextInt(100));
            } else {
                // 5% - Admin operations (very slow, sometimes errors)
                handleAdminOperation(requestId++);
            }
            
            // Variable delay between requests (simulating real traffic)
            // Increased delay to reduce log volume and make graphs more readable
            Thread.sleep(200 + RND.nextInt(300)); // 200-500ms between requests
        }
        
        executor.shutdown();
        executor.awaitTermination(5, TimeUnit.SECONDS);
        System.out.println("\nApplication stopped.");
    }
    
    // ========== API Endpoints (Simulated) ==========
    
    public static void handleBrowseProducts(int requestId) {
        try {
            // Simulate API gateway routing
            apiGateway("GET", "/api/products", requestId);
            
            // Check cache first
            if (cacheGet("products:list") != null) {
                return; // Cache hit
            }
            
            // Query database
            List<Product> products = databaseQueryProducts();
            
            // Store in cache
            cachePut("products:list", products);
            
            // Format response
            formatJsonResponse(products);
            
        } catch (Exception e) {
            handleError("BrowseProducts", e);
        }
    }
    
    public static void handleViewProduct(int requestId, int productId) {
        try {
            apiGateway("GET", "/api/products/" + productId, requestId);
            
            String cacheKey = "product:" + productId;
            Product product = (Product) cacheGet(cacheKey);
            
            if (product == null) {
                // Cache miss - query database
                product = databaseGetProduct(productId);
                if (product != null) {
                    cachePut(cacheKey, product);
                } else {
                    throw new NotFoundException("Product not found: " + productId);
                }
            }
            
            // Simulate external service call (product recommendations)
            List<Product> recommendations = externalServiceGetRecommendations(productId);
            
            formatJsonResponse(product);
            
        } catch (NotFoundException e) {
            handleError("ViewProduct", e);
        } catch (Exception e) {
            handleError("ViewProduct", e);
        }
    }
    
    public static void handleAddToCart(int requestId, int productId, int quantity) {
        try {
            apiGateway("POST", "/api/cart/add", requestId);
            
            // Validate product
            Product product = databaseGetProduct(productId);
            if (product == null) {
                throw new NotFoundException("Product not found");
            }
            
            // Check inventory
            if (!inventoryServiceCheckStock(productId, quantity)) {
                throw new InsufficientStockException("Not enough stock");
            }
            
            // Add to cart (database operation)
            cartServiceAddItem("user" + requestId % 100, productId, quantity);
            
            // Update cache
            cacheInvalidate("cart:user" + requestId % 100);
            
            formatJsonResponse(Map.of("status", "success"));
            
        } catch (Exception e) {
            handleError("AddToCart", e);
        }
    }
    
    public static void handleCheckout(int requestId, String userId) {
        try {
            apiGateway("POST", "/api/checkout", requestId);
            
            // Get cart
            List<CartItem> cart = cartServiceGetCart(userId);
            if (cart.isEmpty()) {
                throw new ValidationException("Cart is empty");
            }
            
            // Validate user
            User user = userServiceGetUser(userId);
            if (user == null) {
                throw new NotFoundException("User not found");
            }
            
            // Calculate total
            double total = calculateTotal(cart);
            
            // Payment processing (external service, can be slow)
            PaymentResult payment = paymentServiceProcessPayment(userId, total);
            if (!payment.success) {
                throw new PaymentException("Payment failed: " + payment.message);
            }
            
            // Create order
            Order order = orderServiceCreateOrder(userId, cart, total);
            
            // Update inventory
            inventoryServiceReserveItems(cart);
            
            // Send confirmation email (background job)
            jobQueue.offer(new Job("send_email", order.orderId, userId));
            
            // Update metrics
            totalRevenue.addAndGet((long) total);
            
            formatJsonResponse(order);
            
        } catch (Exception e) {
            handleError("Checkout", e);
        }
    }
    
    public static void handleAdminOperation(int requestId) {
        try {
            apiGateway("POST", "/api/admin/report", requestId);
            
            // Simulate slow admin operations
            if (requestId % 20 == 0) {
                // Sometimes very slow (generating reports)
                generateSalesReport();
            } else if (requestId % 15 == 0) {
                // Sometimes errors
                throw new UnauthorizedException("Admin access denied");
            } else {
                // Normal admin query
                adminQueryMetrics();
            }
            
        } catch (Exception e) {
            handleError("AdminOperation", e);
        }
    }
    
    // ========== Service Layer ==========
    
    public static void apiGateway(String method, String path, int requestId) {
        // Simulate API gateway overhead
        sleep(5, 15);
        
        // Logging
        if (RND.nextDouble() < 0.1) {
            logRequest(method, path, requestId);
        }
        
        // Authentication check (sometimes slow)
        if (RND.nextDouble() < 0.05) {
            authenticateRequest(requestId);
        }
    }
    
    public static List<Product> databaseQueryProducts() {
        // Simulate database query
        sleep(30, 80);
        
        // Sometimes slow queries (N+1 problem simulation)
        if (RND.nextDouble() < 0.1) {
            sleep(200, 500); // Slow query
        }
        
        List<Product> products = new ArrayList<>();
        for (int i = 0; i < 20; i++) {
            products.add(new Product(i, "Product " + i, 10.0 + RND.nextDouble() * 100));
        }
        return products;
    }
    
    public static Product databaseGetProduct(int productId) {
        sleep(20, 60);
        
        // Simulate database lookup
        return productCache.getOrDefault("product:" + productId, 
            new Product(productId, "Product " + productId, 50.0));
    }
    
    public static boolean inventoryServiceCheckStock(int productId, int quantity) {
        sleep(15, 40);
        
        // Simulate external inventory service
        if (RND.nextDouble() < 0.02) {
            // Sometimes timeout
            sleep(500, 1000);
            return false;
        }
        
        return RND.nextDouble() > 0.1; // 90% in stock
    }
    
    public static void inventoryServiceReserveItems(List<CartItem> cart) {
        sleep(50, 150);
        
        // Simulate batch inventory update
        for (CartItem item : cart) {
            sleep(10, 20);
        }
    }
    
    public static void cartServiceAddItem(String userId, int productId, int quantity) {
        sleep(25, 70);
        
        // Database write operation
        databaseWrite("cart", userId, productId, quantity);
    }
    
    public static List<CartItem> cartServiceGetCart(String userId) {
        sleep(30, 80);
        
        List<CartItem> cart = new ArrayList<>();
        for (int i = 0; i < RND.nextInt(5) + 1; i++) {
            cart.add(new CartItem(RND.nextInt(1000), RND.nextInt(3) + 1));
        }
        return cart;
    }
    
    public static User userServiceGetUser(String userId) {
        sleep(20, 50);
        
        return userDatabase.computeIfAbsent(userId, 
            k -> new User(k, "User " + k));
    }
    
    public static double calculateTotal(List<CartItem> cart) {
        sleep(10, 30);
        
        double total = 0.0;
        for (CartItem item : cart) {
            Product product = databaseGetProduct(item.productId);
            total += product.price * item.quantity;
            
            // Apply tax calculation
            total = applyTax(total);
        }
        return total;
    }
    
    public static double applyTax(double amount) {
        sleep(5, 15);
        return amount * 1.08; // 8% tax
    }
    
    public static PaymentResult paymentServiceProcessPayment(String userId, double amount) {
        // External payment service - can be slow
        sleep(100, 300);
        
        // Sometimes payment gateway is slow
        if (RND.nextDouble() < 0.05) {
            sleep(500, 1500); // Payment gateway timeout
        }
        
        // Sometimes payment fails
        if (RND.nextDouble() < 0.03) {
            return new PaymentResult(false, "Insufficient funds");
        }
        
        return new PaymentResult(true, "Payment successful");
    }
    
    public static Order orderServiceCreateOrder(String userId, List<CartItem> cart, double total) {
        sleep(50, 120);
        
        long orderId = System.currentTimeMillis();
        Order order = new Order(orderId, userId, cart, total);
        orderDatabase.put(orderId, order);
        
        // Database commit simulation
        databaseCommit();
        
        return order;
    }
    
    public static List<Product> externalServiceGetRecommendations(int productId) {
        // External recommendation service
        sleep(80, 200);
        
        // Sometimes external service is down
        if (RND.nextDouble() < 0.02) {
            throw new ExternalServiceException("Recommendation service unavailable");
        }
        
        List<Product> recommendations = new ArrayList<>();
        for (int i = 0; i < 5; i++) {
            recommendations.add(new Product(productId + i, "Recommended " + i, 30.0));
        }
        return recommendations;
    }
    
    public static void generateSalesReport() {
        // Very slow operation
        sleep(1000, 3000);
        
        // Simulate complex report generation
        for (int i = 0; i < 100; i++) {
            databaseQueryProducts(); // Simulate data aggregation
            sleep(10, 20);
        }
    }
    
    public static void adminQueryMetrics() {
        sleep(50, 150);
        
        // Query various metrics
        databaseQuery("SELECT COUNT(*) FROM orders");
        databaseQuery("SELECT SUM(total) FROM orders");
    }
    
    // ========== Infrastructure Layer ==========
    
    public static Object cacheGet(String key) {
        sleep(2, 8);
        return productCache.get(key);
    }
    
    public static void cachePut(String key, Object value) {
        sleep(3, 10);
        if (value instanceof Product) {
            productCache.put(key, (Product) value);
        }
    }
    
    public static void cacheInvalidate(String key) {
        sleep(1, 5);
        productCache.remove(key);
    }
    
    public static void databaseWrite(String table, Object... values) {
        sleep(40, 100);
        
        // Sometimes database is slow
        if (RND.nextDouble() < 0.05) {
            sleep(200, 500);
        }
    }
    
    public static void databaseCommit() {
        sleep(20, 60);
    }
    
    public static void databaseQuery(String sql) {
        sleep(30, 100);
    }
    
    public static void authenticateRequest(int requestId) {
        sleep(10, 30);
        
        // Sometimes auth service is slow
        if (RND.nextDouble() < 0.1) {
            sleep(100, 300);
        }
    }
    
    public static void logRequest(String method, String path, int requestId) {
        sleep(1, 5);
    }
    
    public static void formatJsonResponse(Object data) {
        sleep(5, 15);
    }
    
    public static void handleError(String operation, Exception e) {
        sleep(10, 30);
        // Error handling logic
    }
    
    // ========== Background Jobs ==========
    
    static class BackgroundJobProcessor implements Runnable {
        @Override
        public void run() {
            while (running) {
                try {
                    Job job = jobQueue.poll(1, TimeUnit.SECONDS);
                    if (job != null) {
                        processJob(job);
                    }
                } catch (InterruptedException e) {
                    break;
                }
            }
        }
        
        private void processJob(Job job) {
            switch (job.type) {
                case "send_email":
                    emailServiceSendOrderConfirmation(job.orderId, job.userId);
                    break;
                case "cleanup":
                    cacheServiceCleanup();
                    break;
            }
        }
    }
    
    public static void emailServiceSendOrderConfirmation(long orderId, String userId) {
        sleep(50, 150);
        
        // Simulate external email service
        if (RND.nextDouble() < 0.05) {
            sleep(500, 1000); // Email service slow
        }
    }
    
    public static void cacheServiceCleanup() {
        sleep(100, 300);
        
        // Cleanup old cache entries
        int removed = 0;
        for (String key : new ArrayList<>(productCache.keySet())) {
            if (RND.nextDouble() < 0.1) {
                productCache.remove(key);
                removed++;
            }
        }
    }
    
    static class MetricsReporter implements Runnable {
        @Override
        public void run() {
            while (running) {
                try {
                    Thread.sleep(30000); // Every 30 seconds
                    System.out.println(String.format(
                        "[Metrics] Requests: %d, Revenue: $%.2f, Cache Size: %d, Queue Size: %d",
                        requestCounter.get(), totalRevenue.get() / 100.0, 
                        productCache.size(), jobQueue.size()));
                } catch (InterruptedException e) {
                    break;
                }
            }
        }
    }
    
    // ========== Utilities ==========
    
    public static void sleep(int minMs, int maxMs) {
        try {
            int duration = minMs + RND.nextInt(Math.max(1, maxMs - minMs));
            Thread.sleep(duration);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
    
    public static void initializeData() {
        for (int i = 0; i < 100; i++) {
            productCache.put("product:" + i, new Product(i, "Product " + i, 10.0 + RND.nextDouble() * 100));
        }
        
        for (int i = 0; i < 50; i++) {
            userDatabase.put("user" + i, new User("user" + i, "User " + i));
        }
    }
    
    // ========== Data Classes ==========
    
    static class Product {
        int id;
        String name;
        double price;
        
        Product(int id, String name, double price) {
            this.id = id;
            this.name = name;
            this.price = price;
        }
    }
    
    static class User {
        String id;
        String name;
        
        User(String id, String name) {
            this.id = id;
            this.name = name;
        }
    }
    
    static class CartItem {
        int productId;
        int quantity;
        
        CartItem(int productId, int quantity) {
            this.productId = productId;
            this.quantity = quantity;
        }
    }
    
    static class Order {
        long orderId;
        String userId;
        List<CartItem> items;
        double total;
        
        Order(long orderId, String userId, List<CartItem> items, double total) {
            this.orderId = orderId;
            this.userId = userId;
            this.items = items;
            this.total = total;
        }
    }
    
    static class PaymentResult {
        boolean success;
        String message;
        
        PaymentResult(boolean success, String message) {
            this.success = success;
            this.message = message;
        }
    }
    
    static class Job {
        String type;
        long orderId;
        String userId;
        
        Job(String type, long orderId, String userId) {
            this.type = type;
            this.orderId = orderId;
            this.userId = userId;
        }
    }
    
    // ========== Custom Exceptions ==========
    
    static class NotFoundException extends RuntimeException {
        NotFoundException(String msg) { super(msg); }
    }
    
    static class ValidationException extends RuntimeException {
        ValidationException(String msg) { super(msg); }
    }
    
    static class PaymentException extends RuntimeException {
        PaymentException(String msg) { super(msg); }
    }
    
    static class InsufficientStockException extends RuntimeException {
        InsufficientStockException(String msg) { super(msg); }
    }
    
    static class UnauthorizedException extends RuntimeException {
        UnauthorizedException(String msg) { super(msg); }
    }
    
    static class ExternalServiceException extends RuntimeException {
        ExternalServiceException(String msg) { super(msg); }
    }
}

