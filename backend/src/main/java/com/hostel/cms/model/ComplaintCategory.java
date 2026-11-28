package com.hostel.cms.model;

public class ComplaintCategory {
    private Integer categoryId;
    private String categoryName;
    private String defaultPriority;

    public ComplaintCategory() {}

    public ComplaintCategory(Integer categoryId, String categoryName) {
        this(categoryId, categoryName, "Medium");
    }

    public ComplaintCategory(Integer categoryId, String categoryName, String defaultPriority) {
        this.categoryId = categoryId;
        this.categoryName = categoryName;
        this.defaultPriority = defaultPriority;
    }

    public Integer getCategoryId() { return categoryId; }
    public void setCategoryId(Integer categoryId) { this.categoryId = categoryId; }

    public String getCategoryName() { return categoryName; }
    public void setCategoryName(String categoryName) { this.categoryName = categoryName; }

    public String getDefaultPriority() { return defaultPriority; }
    public void setDefaultPriority(String defaultPriority) { this.defaultPriority = defaultPriority; }
}
