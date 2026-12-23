package com.smug.school.enrollment;

public enum EnrollmentStatus {
    ACTIVE("active"),
    PASSED("passed"),
    REPEATED("repeated"),
    LEFT("left");

    private final String dbValue;

    EnrollmentStatus(String dbValue) {
        this.dbValue = dbValue;
    }

    public String getDbValue() {
        return dbValue;
    }

    public static EnrollmentStatus fromDbValue(String dbValue) {
        if (dbValue == null) {
            return null;
        }
        for (EnrollmentStatus status : values()) {
            if (status.dbValue.equals(dbValue)) {
                return status;
            }
        }
        throw new IllegalArgumentException("Unknown enrollment status: " + dbValue);
    }
}
