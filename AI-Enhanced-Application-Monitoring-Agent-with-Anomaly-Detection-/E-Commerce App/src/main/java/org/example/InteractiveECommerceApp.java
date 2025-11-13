package org.example;

import java.io.*;
import java.net.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Interactive E-Commerce Application with HTTP Server
 * 
 * Provides a simple HTTP interface to trigger different scenarios:
 * - GET /api/products - Browse products
 * - GET /api/products/{id} - View product
 * - POST /api/cart/add?productId=X&quantity=Y - Add to cart
 * - POST /api/checkout?userId=X - Checkout
 * - GET /api/admin/report - Admin report (slow)
 * - GET /api/stress?requests=N - Trigger stress test
 * - GET /api/spike - Trigger performance spike
 * - GET /api/error - Trigger error scenario
 */
public class InteractiveECommerceApp {
    
    private static final AtomicBoolean running = new AtomicBoolean(true);
    private static ExecutorService executor;
    
    public static void main(String[] args) throws Exception {
        int port = args.length > 0 ? Integer.parseInt(args[0]) : 8080;
        
        System.out.println("╔════════════════════════════════════════════════════════╗");
        System.out.println("║   Interactive E-Commerce Application                  ║");
        System.out.println("║   APM Agent Test Application with HTTP Interface        ║");
        System.out.println("╚════════════════════════════════════════════════════════╝");
        System.out.println();
        System.out.println("Starting HTTP server on port " + port + "...");
        System.out.println();
        System.out.println("Available endpoints:");
        System.out.println("  GET  http://localhost:" + port + "/api/products");
        System.out.println("  GET  http://localhost:" + port + "/api/products/{id}");
        System.out.println("  POST http://localhost:" + port + "/api/cart/add?productId=X&quantity=Y");
        System.out.println("  POST http://localhost:" + port + "/api/checkout?userId=user1");
        System.out.println("  GET  http://localhost:" + port + "/api/admin/report");
        System.out.println("  GET  http://localhost:" + port + "/api/stress?requests=100");
        System.out.println("  GET  http://localhost:" + port + "/api/spike");
        System.out.println("  GET  http://localhost:" + port + "/api/error");
        System.out.println();
        System.out.println("Monitor with APM Dashboard!");
        System.out.println();
        
        // Initialize ECommerceApp data
        ECommerceApp.initializeData();
        
        // Start background services
        executor = Executors.newFixedThreadPool(10);
        executor.submit(new ECommerceApp.BackgroundJobProcessor());
        executor.submit(new ECommerceApp.MetricsReporter());
        
        // Start HTTP server
        ServerSocket serverSocket = new ServerSocket(port);
        System.out.println("Server started! Waiting for requests...");
        System.out.println("Press Ctrl+C to stop.");
        System.out.println();
        
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            running.set(false);
            try {
                serverSocket.close();
            } catch (IOException e) {}
            if (executor != null) {
                executor.shutdown();
            }
        }));
        
        while (running.get()) {
            try {
                Socket clientSocket = serverSocket.accept();
                executor.submit(new RequestHandler(clientSocket));
            } catch (IOException e) {
                if (running.get()) {
                    System.err.println("Error accepting connection: " + e.getMessage());
                }
            }
        }
    }
    
    static class RequestHandler implements Runnable {
        private final Socket socket;
        
        RequestHandler(Socket socket) {
            this.socket = socket;
        }
        
        @Override
        public void run() {
            try (BufferedReader in = new BufferedReader(
                    new InputStreamReader(socket.getInputStream()));
                 PrintWriter out = new PrintWriter(
                    socket.getOutputStream(), true)) {
                
                String requestLine = in.readLine();
                if (requestLine == null) return;
                
                String[] parts = requestLine.split(" ");
                if (parts.length < 2) return;
                
                String method = parts[0];
                String path = parts[1];
                
                // Parse query parameters
                Map<String, String> params = new HashMap<>();
                int qIdx = path.indexOf('?');
                if (qIdx >= 0) {
                    String query = path.substring(qIdx + 1);
                    path = path.substring(0, qIdx);
                    
                    for (String pair : query.split("&")) {
                        String[] kv = pair.split("=", 2);
                        if (kv.length == 2) {
                            params.put(kv[0], URLDecoder.decode(kv[1], "UTF-8"));
                        }
                    }
                }
                
                // Read remaining headers (simple)
                while (in.ready()) {
                    String line = in.readLine();
                    if (line == null || line.isEmpty()) break;
                }
                
                // Handle request
                String response = handleRequest(method, path, params);
                
                // Send HTTP response
                out.println("HTTP/1.1 200 OK");
                out.println("Content-Type: application/json");
                out.println("Content-Length: " + response.length());
                out.println("Connection: close");
                out.println();
                out.println(response);
                
            } catch (Exception e) {
                System.err.println("Error handling request: " + e.getMessage());
            } finally {
                try {
                    socket.close();
                } catch (IOException e) {}
            }
        }
        
        private String handleRequest(String method, String path, Map<String, String> params) {
            int requestId = ECommerceApp.requestCounter.incrementAndGet();
            
            try {
                if (path.equals("/api/products") && method.equals("GET")) {
                    ECommerceApp.handleBrowseProducts(requestId);
                    return "{\"status\":\"success\",\"message\":\"Products retrieved\"}";
                    
                } else if (path.startsWith("/api/products/") && method.equals("GET")) {
                    int productId = Integer.parseInt(path.substring("/api/products/".length()));
                    ECommerceApp.handleViewProduct(requestId, productId);
                    return "{\"status\":\"success\",\"productId\":" + productId + "}";
                    
                } else if (path.equals("/api/cart/add") && method.equals("POST")) {
                    int productId = Integer.parseInt(params.getOrDefault("productId", "0"));
                    int quantity = Integer.parseInt(params.getOrDefault("quantity", "1"));
                    ECommerceApp.handleAddToCart(requestId, productId, quantity);
                    return "{\"status\":\"success\",\"message\":\"Added to cart\"}";
                    
                } else if (path.equals("/api/checkout") && method.equals("POST")) {
                    String userId = params.getOrDefault("userId", "user1");
                    ECommerceApp.handleCheckout(requestId, userId);
                    return "{\"status\":\"success\",\"message\":\"Checkout completed\"}";
                    
                } else if (path.equals("/api/admin/report") && method.equals("GET")) {
                    ECommerceApp.handleAdminOperation(requestId);
                    return "{\"status\":\"success\",\"message\":\"Report generated\"}";
                    
                } else if (path.equals("/api/stress") && method.equals("GET")) {
                    int numRequests = Integer.parseInt(params.getOrDefault("requests", "10"));
                    return triggerStressTest(numRequests);
                    
                } else if (path.equals("/api/spike") && method.equals("GET")) {
                    return triggerSpike();
                    
                } else if (path.equals("/api/error") && method.equals("GET")) {
                    return triggerErrorScenario();
                    
                } else if (path.equals("/") || path.equals("/health")) {
                    return "{\"status\":\"healthy\",\"requests\":\"" + requestId + "\"}";
                    
                } else {
                    return "{\"status\":\"error\",\"message\":\"Unknown endpoint: " + path + "\"}";
                }
                
            } catch (Exception e) {
                return "{\"status\":\"error\",\"message\":\"" + e.getMessage() + "\"}";
            }
        }
        
        private String triggerStressTest(int numRequests) {
            System.out.println("Triggering stress test with " + numRequests + " requests...");
            
            executor.submit(() -> {
                for (int i = 0; i < numRequests; i++) {
                    int reqId = ECommerceApp.requestCounter.incrementAndGet();
                    int type = i % 4;
                    
                    switch (type) {
                        case 0:
                            ECommerceApp.handleBrowseProducts(reqId);
                            break;
                        case 1:
                            ECommerceApp.handleViewProduct(reqId, i % 100);
                            break;
                        case 2:
                            ECommerceApp.handleAddToCart(reqId, i % 100, 1);
                            break;
                        case 3:
                            ECommerceApp.handleCheckout(reqId, "user" + (i % 10));
                            break;
                    }
                    
                    try {
                        Thread.sleep(50); // Delay between requests to reduce log volume
                    } catch (InterruptedException e) {
                        break;
                    }
                }
            });
            
            return "{\"status\":\"success\",\"message\":\"Stress test started with " + numRequests + " requests\"}";
        }
        
        private String triggerSpike() {
            System.out.println("Triggering performance spike...");
            
            executor.submit(() -> {
                // Simulate sudden spike in traffic
                for (int i = 0; i < 50; i++) {
                    int reqId = ECommerceApp.requestCounter.incrementAndGet();
                    ECommerceApp.handleCheckout(reqId, "user" + (i % 10));
                    
                    try {
                        Thread.sleep(5);
                    } catch (InterruptedException e) {
                        break;
                    }
                }
            });
            
            return "{\"status\":\"success\",\"message\":\"Performance spike triggered\"}";
        }
        
        private String triggerErrorScenario() {
            System.out.println("Triggering error scenario...");
            
            executor.submit(() -> {
                // Trigger various error scenarios
                for (int i = 0; i < 10; i++) {
                    int reqId = ECommerceApp.requestCounter.incrementAndGet();
                    
                    try {
                        // Try to access non-existent product
                        ECommerceApp.handleViewProduct(reqId, 99999);
                    } catch (Exception e) {
                        // Expected error
                    }
                    
                    try {
                        // Try checkout with invalid user
                        ECommerceApp.handleCheckout(reqId, "invalid_user");
                    } catch (Exception e) {
                        // Expected error
                    }
                    
                    try {
                        Thread.sleep(100);
                    } catch (InterruptedException e) {
                        break;
                    }
                }
            });
            
            return "{\"status\":\"success\",\"message\":\"Error scenario triggered\"}";
        }
    }
}

