package vbs.com.Expence_Tracker.Dto;

import jakarta.persistence.criteria.CriteriaBuilder;

public class SubCategoryRes {
    private Integer subCategoryId;
    private String subCategoryName;
    private Integer categoryId;
    private String categoryName;

    public Integer getSubCategoryId() {
        return subCategoryId;
    }

    public void setSubCategoryId(Integer subCategoryId) {
        this.subCategoryId = subCategoryId;
    }

    public String getSubCategoryName() {
        return subCategoryName;
    }

    public void setSubCategoryName(String subCategoryName) {
        this.subCategoryName = subCategoryName;
    }

    public Integer getCategoryId() {
        return categoryId;
    }

    public void setCategoryId(Integer categoryId) {
        this.categoryId = categoryId;
    }

    public String getCategoryName() {
        return categoryName;
    }

    public void setCategoryName(String categoryName) {
        this.categoryName = categoryName;
    }

    public SubCategoryRes(Integer subCategoryId, String subCategoryName, Integer categoryId, String categoryName) {
        this.subCategoryId = subCategoryId;
        this.subCategoryName = subCategoryName;
        this.categoryId = categoryId;
        this.categoryName = categoryName;
    }

}
