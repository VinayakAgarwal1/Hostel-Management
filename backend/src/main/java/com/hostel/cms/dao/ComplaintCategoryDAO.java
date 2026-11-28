package com.hostel.cms.dao;

import com.hostel.cms.model.ComplaintCategory;
import java.util.List;
import java.util.Optional;

public interface ComplaintCategoryDAO {
    List<ComplaintCategory> findAll();
    Optional<ComplaintCategory> findById(int categoryId);
}
