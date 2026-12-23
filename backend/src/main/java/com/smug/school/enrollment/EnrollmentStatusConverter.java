package com.smug.school.enrollment;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

@Converter(autoApply = true)
public class EnrollmentStatusConverter implements AttributeConverter<EnrollmentStatus, String> {

    @Override
    public String convertToDatabaseColumn(EnrollmentStatus attribute) {
        return attribute == null ? null : attribute.getDbValue();
    }

    @Override
    public EnrollmentStatus convertToEntityAttribute(String dbData) {
        return EnrollmentStatus.fromDbValue(dbData);
    }
}
