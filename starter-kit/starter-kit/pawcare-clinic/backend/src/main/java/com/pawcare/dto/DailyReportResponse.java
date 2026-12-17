package com.pawcare.dto;

import java.time.LocalDate;

public record DailyReportResponse(
    LocalDate date,
    KennelCapacity small,
    KennelCapacity large,
    int completedCount,
    int baseRevenue,
    int rescheduleFeeRevenue,
    int totalDiscount,
    int netRevenue) {

  public record KennelCapacity(long used, long available, int capacity) {}
}
