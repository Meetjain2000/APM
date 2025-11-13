package org.example;

public class TestApp {
    public static void main(String[] args) {
        System.out.println("Starting TestApp...");
        performTask();
    }

    public static void performTask() {
        try {
            Thread.sleep(500); // Simulate work
            subTask1();
            subTask2();
        } catch (InterruptedException e) {
            // Handle the exception
            System.err.println("Task interrupted: " + e.getMessage());
        }
        System.out.println("Task performed.");
    }

    public static void subTask1() {
        System.out.println("Executing subTask1...");
        try {
            Thread.sleep(200); // Simulate sub-task work

            
        } catch (InterruptedException e) {
            // Handle the exception
            System.err.println("SubTask1 interrupted: " + e.getMessage());
        }
        System.out.println("SubTask1 completed.");
    }

    public static void subTask2() {
        System.out.println("Executing subTask2...");
        try {
            Thread.sleep(300); // Simulate sub-task work
        } catch (InterruptedException e) {
            // Handle the exception
            System.err.println("SubTask2 interrupted: " + e.getMessage());
        }
        System.out.println("SubTask2 completed.");
    }

    public static void subSubTask() {
        System.out.println("Executing subSubTask...");
        try {
            Thread.sleep(100); // Simulate deeper nested task
        } catch (InterruptedException e) {
            // Handle the exception
            System.err.println("SubSubTask interrupted: " + e.getMessage());
        }
        System.out.println("SubSubTask completed.");
    }
}
