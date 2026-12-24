package com.smug.solverprototype.domain;

public record TimeSlot(
        String id,
        int dayNo,
        int periodNo,
        String startTime,
        String endTime,
        boolean enabled
) {
    public String dayName() {
        return switch (dayNo) {
            case 1 -> "Sunday";
            case 2 -> "Monday";
            case 3 -> "Tuesday";
            case 4 -> "Wednesday";
            case 5 -> "Thursday";
            default -> "Day" + dayNo;
        };
    }

    public String label() {
        return dayName() + " P" + periodNo;
    }
}
