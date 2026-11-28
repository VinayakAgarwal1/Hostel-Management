package com.hostel.cms;

import com.hostel.cms.dto.ComplaintCreateRequest;
import com.hostel.cms.dto.FeedbackRequest;
import com.hostel.cms.model.Complaint;
import com.hostel.cms.model.ComplaintFeedback;
import com.hostel.cms.service.ComplaintService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
class ComplaintServiceTest {

    @Autowired
    private ComplaintService complaintService;

    @Test
    @DisplayName("Service Test 1: Create complaint with missing fields throws exception")
    void testCreateComplaintValidation() {
        ComplaintCreateRequest req = new ComplaintCreateRequest();
        req.setDescription(""); // empty description
        assertThrows(IllegalArgumentException.class, () -> complaintService.createComplaint(req));
    }

    @Test
    @DisplayName("Service Test 2: Valid complaint creation flows to DB")
    void testCreateComplaintSuccess() {
        ComplaintCreateRequest req = new ComplaintCreateRequest();
        req.setUserId(2);
        req.setCategoryId(2);
        req.setDepartmentId(8);
        req.setDescription("Service Test: Tap dripping in washroom second floor");
        req.setPriority("Medium");

        Complaint created = complaintService.createComplaint(req);
        assertNotNull(created);
        assertEquals("In Progress", created.getStatus());
        assertEquals(16, created.getAssignedStaffId()); // Bharat Lal (staff 16) has 0 active plumbing complaints vs Nirmal Das (staff 17) with 1
        assertEquals("High", created.getPriority()); // Category 2 (Water Leakage & Supply) defaults to High
        assertEquals("Ananya Iyer", created.getUserName());

        // Warden can still reassign to another worker in that wing
        assertTrue(complaintService.assignStaff(created.getComplaintId(), 17, "WARDEN"));
        Complaint reassigned = complaintService.getComplaintById(created.getComplaintId()).orElseThrow();
        assertEquals(17, reassigned.getAssignedStaffId());
    }

    @Test
    @DisplayName("Service Test 3: Feedback validation - rating must be between 1 and 5")
    void testFeedbackValidation() {
        FeedbackRequest invalidFeedback = new FeedbackRequest(7, "Out of bounds rating");
        assertThrows(IllegalArgumentException.class, () ->
                complaintService.submitFeedback(1, invalidFeedback)
        );
    }

    @Test
    @DisplayName("Service Test 4: Cannot submit feedback on Pending complaints")
    void testFeedbackOnPendingComplaint() {
        FeedbackRequest req = new FeedbackRequest(5, "Great work!");
        // Complaint ID 9 is Pending in sample data
        assertThrows(IllegalStateException.class, () ->
                complaintService.submitFeedback(9, req)
        );
    }

    @Test
    @DisplayName("Service Test 5: Status update to Resolved sets dateResolved and history")
    void testUpdateStatusToResolved() {
        boolean updated = complaintService.updateStatus(3, "Resolved");
        assertTrue(updated);

        var history = complaintService.getStatusHistory(3);
        assertFalse(history.isEmpty());
        assertTrue(history.stream().anyMatch(h -> "Resolved".equals(h.getStatus())));
    }

    @Test
    @DisplayName("Service Test 6: Only Warden can assign staff and change priority")
    void testRolePermissionsForAssignAndPriority() {
        assertThrows(SecurityException.class, () -> complaintService.assignStaff(5, 10, "STAFF"));
        assertThrows(SecurityException.class, () -> complaintService.updatePriority(5, "High", "STUDENT"));
        assertTrue(complaintService.updatePriority(5, "High", "WARDEN"));
        assertEquals("High", complaintService.getComplaintById(5).orElseThrow().getPriority());
    }

    @Test
    @DisplayName("Service Test 7: Staff marks Service Done, Student or Warden marks Completed")
    void testServiceDoneToCompletedWorkflow() {
        assertTrue(complaintService.assignStaff(15, 10, "WARDEN"));
        assertEquals("In Progress", complaintService.getComplaintById(15).orElseThrow().getStatus());

        assertThrows(SecurityException.class, () -> complaintService.updateStatus(15, "Completed", "STAFF", null));
        assertTrue(complaintService.updateStatus(15, "Service Done", "STAFF", null));
        assertEquals("Service Done", complaintService.getComplaintById(15).orElseThrow().getStatus());

        assertThrows(SecurityException.class, () -> complaintService.updateStatus(15, "Completed", "STUDENT", 1));
        assertTrue(complaintService.updateStatus(15, "Completed", "STUDENT", 15));
        Complaint done = complaintService.getComplaintById(15).orElseThrow();
        assertEquals("Completed", done.getStatus());
        assertNotNull(done.getDateResolved());
    }
}
