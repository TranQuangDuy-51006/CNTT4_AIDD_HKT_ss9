package com.pawcare.service;

import com.pawcare.dto.DailyReportResponse;
import com.pawcare.dto.DailyReportResponse.KennelCapacity;
import com.pawcare.entity.KennelType;
import com.pawcare.entity.Stay;
import com.pawcare.entity.StayStatus;
import com.pawcare.repository.StayRepository;
import java.time.LocalDate;
import java.util.List;
import org.springframework.stereotype.Service;

@Service
public class ReportService {

  private final StayRepository stayRepository;

  public ReportService(StayRepository stayRepository) {
    this.stayRepository = stayRepository;
  }

  public DailyReportResponse getDailyReport(String rawDate) {
    LocalDate date = DateParser.parseStrictDate(rawDate, "date");

    long smallUsed =
        stayRepository.countByCheckInDateAndKennelTypeAndStatus(
            date, KennelType.SMALL, StayStatus.BOOKED);
    long largeUsed =
        stayRepository.countByCheckInDateAndKennelTypeAndStatus(
            date, KennelType.LARGE, StayStatus.BOOKED);

    int cap = StayService.MAX_CAPACITY_PER_TYPE;
    KennelCapacity smallCapacity = new KennelCapacity(smallUsed, Math.max(0, cap - smallUsed), cap);
    KennelCapacity largeCapacity = new KennelCapacity(largeUsed, Math.max(0, cap - largeUsed), cap);

    List<Stay> completedStays = stayRepository.findByCheckInDateAndStatus(date, StayStatus.COMPLETED);
    int completedCount = completedStays.size();
    int baseRevenue = 0;
    int rescheduleFeeRevenue = 0;
    int totalDiscount = 0;
    int netRevenue = 0;

    for (Stay stay : completedStays) {
      int price = stay.getTotalPrice() != null ? stay.getTotalPrice() : 0;
      int fee = stay.getTotalFee();
      int discount = stay.getDiscount();
      int finalAmt =
          stay.getFinalAmount() != null ? stay.getFinalAmount() : (price + fee - discount);

      baseRevenue += price;
      rescheduleFeeRevenue += fee;
      totalDiscount += discount;
      netRevenue += finalAmt;
    }

    return new DailyReportResponse(
        date,
        smallCapacity,
        largeCapacity,
        completedCount,
        baseRevenue,
        rescheduleFeeRevenue,
        totalDiscount,
        netRevenue);
  }
}
