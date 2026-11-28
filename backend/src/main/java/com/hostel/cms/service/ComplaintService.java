package com.hostel.cms.service;

import com.hostel.cms.dao.ComplaintCategoryDAO;
import com.hostel.cms.dao.ComplaintDAO;
import com.hostel.cms.dao.FeedbackDAO;
import com.hostel.cms.dao.StaffDAO;
import com.hostel.cms.dto.ComplaintCreateRequest;
import com.hostel.cms.dto.FeedbackRequest;
import com.hostel.cms.model.Complaint;
import com.hostel.cms.model.ComplaintCategory;
import com.hostel.cms.model.ComplaintFeedback;
import com.hostel.cms.model.ComplaintStatusHistory;
import com.hostel.cms.model.Staff;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Timestamp;
import java.util.List;
import java.util.Optional;

@Service
public class ComplaintService {

    private final ComplaintDAO complaintDAO;
    private final FeedbackDAO feedbackDAO;
    private final ComplaintCategoryDAO categoryDAO;
    private final StaffDAO staffDAO;

    public ComplaintService(
            ComplaintDAO complaintDAO,
            FeedbackDAO feedbackDAO,
            ComplaintCategoryDAO categoryDAO,
            StaffDAO staffDAO
    ) {
        this.complaintDAO = complaintDAO;
        this.feedbackDAO = feedbackDAO;
        this.categoryDAO = categoryDAO;
        this.staffDAO = staffDAO;
    }

    public List<Complaint> getComplaints(String status, Integer departmentId, String priority, Integer userId) {
        return complaintDAO.findFiltered(status, departmentId, priority, userId);
    }

    public Optional<Complaint> getComplaintById(int complaintId) {
        return complaintDAO.findById(complaintId);
    }

    @Transactional
    public Complaint createComplaint(ComplaintCreateRequest req) {
        if (req.getUserId() == null || req.getCategoryId() == null || req.getDepartmentId() == null) {
            throw new IllegalArgumentException("User ID, Category ID, and Department ID are required.");
        }
        if (req.getDescription() == null || req.getDescription().trim().isEmpty()) {
            throw new IllegalArgumentException("Description cannot be empty.");
        }

        ComplaintCategory category = categoryDAO.findById(req.getCategoryId())
                .orElseThrow(() -> new IllegalArgumentException("Invalid category ID: " + req.getCategoryId()));
        String defaultPriority = category.getDefaultPriority() != null ? category.getDefaultPriority() : "Medium";

        Complaint complaint = new Complaint();
        complaint.setUserId(req.getUserId());
        complaint.setCategoryId(req.getCategoryId());
        complaint.setDepartmentId(req.getDepartmentId());
        complaint.setDescription(req.getDescription().trim());
        complaint.setPriority(defaultPriority);

        Complaint created = complaintDAO.create(complaint);
        if (created.getComplaintId() != null) {
            Optional<Staff> leastLoaded = staffDAO.findLeastLoadedByDepartment(req.getDepartmentId());
            leastLoaded.ifPresent(staff -> complaintDAO.assignStaff(created.getComplaintId(), staff.getStaffId()));
        }
        return complaintDAO.findById(created.getComplaintId()).orElse(created);
    }

    @Transactional
    public boolean updatePriority(int complaintId, String priority, String actorRole) {
        if (actorRole != null && !actorRole.isBlank() && !"WARDEN".equalsIgnoreCase(actorRole)) {
            throw new SecurityException("Only the warden can change complaint priority.");
        }
        complaintDAO.findById(complaintId)
                .orElseThrow(() -> new IllegalArgumentException("Complaint with ID " + complaintId + " not found."));

        String normalized = normalizePriority(priority);
        return complaintDAO.updatePriority(complaintId, normalized);
    }

    @Transactional
    public boolean updateStatus(int complaintId, String newStatus) {
        return updateStatus(complaintId, newStatus, null, null);
    }

    @Transactional
    public boolean updateStatus(int complaintId, String newStatus, String actorRole, Integer actorUserId) {
        Complaint complaint = complaintDAO.findById(complaintId)
                .orElseThrow(() -> new IllegalArgumentException("Complaint with ID " + complaintId + " not found."));

        String normalizedStatus = normalizeStatus(newStatus);

        if (actorRole != null && !actorRole.isBlank()) {
            if ("STAFF".equalsIgnoreCase(actorRole)) {
                if (!"Service Done".equals(normalizedStatus)) {
                    throw new SecurityException("Technicians can only mark assigned work as Service Done; completion must be confirmed by the resident or warden.");
                }
                if (!"In Progress".equalsIgnoreCase(complaint.getStatus())) {
                    throw new IllegalStateException("Ticket must be In Progress before marking Service Done.");
                }
            } else if ("STUDENT".equalsIgnoreCase(actorRole)) {
                if (!"Completed".equals(normalizedStatus)) {
                    throw new SecurityException("Residents can only mark Service Done complaints as Completed.");
                }
                if (actorUserId != null && !actorUserId.equals(complaint.getUserId())) {
                    throw new SecurityException("You can only complete your own complaints.");
                }
                if (!"Service Done".equalsIgnoreCase(complaint.getStatus())) {
                    throw new IllegalStateException("A complaint can be marked Completed only after the technician marks Service Done.");
                }
            } else if (!"WARDEN".equalsIgnoreCase(actorRole)) {
                throw new SecurityException("Unauthorized role for status update.");
            }
        }

        Timestamp dateResolved = null;
        if ("Resolved".equalsIgnoreCase(normalizedStatus) || "Completed".equalsIgnoreCase(normalizedStatus)) {
            dateResolved = new Timestamp(System.currentTimeMillis());
        }

        return complaintDAO.updateStatus(complaintId, normalizedStatus, dateResolved);
    }

    @Transactional
    public boolean assignStaff(int complaintId, int staffId) {
        return assignStaff(complaintId, staffId, null);
    }

    @Transactional
    public boolean assignStaff(int complaintId, int staffId, String actorRole) {
        if (actorRole != null && !actorRole.isBlank() && !"WARDEN".equalsIgnoreCase(actorRole)) {
            throw new SecurityException("Only the warden can assign technicians.");
        }
        complaintDAO.findById(complaintId)
                .orElseThrow(() -> new IllegalArgumentException("Complaint with ID " + complaintId + " not found."));
        return complaintDAO.assignStaff(complaintId, staffId);
    }

    @Transactional
    public ComplaintFeedback submitFeedback(int complaintId, FeedbackRequest req) {
        Complaint complaint = complaintDAO.findById(complaintId)
                .orElseThrow(() -> new IllegalArgumentException("Complaint with ID " + complaintId + " not found."));

        if (!"Resolved".equalsIgnoreCase(complaint.getStatus()) && !"Completed".equalsIgnoreCase(complaint.getStatus())) {
            throw new IllegalStateException("Feedback can only be submitted for Completed complaints.");
        }

        if (req.getRating() == null || req.getRating() < 1 || req.getRating() > 5) {
            throw new IllegalArgumentException("Rating must be an integer between 1 and 5.");
        }

        ComplaintFeedback feedback = new ComplaintFeedback();
        feedback.setComplaintId(complaintId);
        feedback.setRating(req.getRating());
        feedback.setComments(req.getComments() != null ? req.getComments().trim() : "");

        return feedbackDAO.save(feedback);
    }

    public List<ComplaintStatusHistory> getStatusHistory(int complaintId) {
        return complaintDAO.getStatusHistory(complaintId);
    }

    private String normalizePriority(String priority) {
        if (priority == null) throw new IllegalArgumentException("Priority is required.");
        String p = priority.trim().toLowerCase();
        return switch (p) {
            case "low" -> "Low";
            case "medium" -> "Medium";
            case "high" -> "High";
            default -> throw new IllegalArgumentException("Invalid priority: " + priority + ". Allowed: Low, Medium, High.");
        };
    }

    private String normalizeStatus(String status) {
        if (status == null) throw new IllegalArgumentException("Status is required.");
        String s = status.trim().toLowerCase();
        return switch (s) {
            case "pending" -> "Pending";
            case "in progress" -> "In Progress";
            case "service done" -> "Service Done";
            case "completed" -> "Completed";
            case "resolved" -> "Resolved";
            default -> throw new IllegalArgumentException("Invalid status: " + status);
        };
    }
}
