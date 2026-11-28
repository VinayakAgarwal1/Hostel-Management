package com.hostel.cms.dto;

public class PriorityUpdateRequest {
    private String priority; // Low, Medium, High

    public PriorityUpdateRequest() {}

    public PriorityUpdateRequest(String priority) {
        this.priority = priority;
    }

    public String getPriority() { return priority; }
    public void setPriority(String priority) { this.priority = priority; }
}
