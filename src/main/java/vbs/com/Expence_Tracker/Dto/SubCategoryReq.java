package vbs.com.Expence_Tracker.Dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public class SubCategoryReq {
    // @NotBlank also rejects empty and whitespace-only names before the service runs.
    @NotBlank(message = "Subcategory name is required")
    @Size(max=50)
    private String subCategoryName;
    @NotNull
    private Integer categoryId;

    public Integer getCategoryId() {
        return categoryId;
    }

    public void setCategoryId(Integer categoryId) {
        this.categoryId = categoryId;
    }

    public String getSubCategoryName() {
        return subCategoryName;
    }

    public void setSubCategoryName(String subCategoryName) {
        this.subCategoryName = subCategoryName;
    }

}
