package com.pawcare.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import com.pawcare.dto.CompleteStayRequest;
import com.pawcare.dto.CreateStayRequest;
import com.pawcare.dto.DailyReportResponse;
import com.pawcare.dto.RescheduleRequest;
import com.pawcare.dto.RescheduleResponse;
import com.pawcare.entity.KennelType;
import com.pawcare.entity.RescheduleLog;
import com.pawcare.entity.Stay;
import com.pawcare.entity.StayStatus;
import com.pawcare.exception.ApiException;
import com.pawcare.repository.RescheduleLogRepository;
import com.pawcare.repository.StayRepository;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

@ExtendWith(MockitoExtension.class)
class StayServiceTest {

  @Mock private StayRepository stayRepository;
  @Mock private RescheduleLogRepository rescheduleLogRepository;

  private StayService stayService;
  private ReportService reportService;

  @BeforeEach
  void setUp() {
    stayService = new StayService(stayRepository, rescheduleLogRepository, "2026-12-20");
    reportService = new ReportService(stayRepository);
  }

  private Stay sampleStay(
      Long id,
      String petName,
      KennelType type,
      LocalDate checkIn,
      int nights,
      StayStatus status) {
    Stay s = new Stay();
    s.setId(id);
    s.setPetName(petName);
    s.setOwnerName("Owner " + petName);
    s.setKennelType(type);
    s.setCheckInDate(checkIn);
    s.setNights(nights);
    s.setTotalPrice(type.getPricePerNight() * nights);
    s.setStatus(status);
    return s;
  }

  @Test
  void listStays_trimsAndMatchesCaseInsensitivePetName() {
    Stay milo = sampleStay(1L, "Milo", KennelType.SMALL, LocalDate.of(2026, 12, 25), 2, StayStatus.BOOKED);
    Stay bong = sampleStay(2L, "Bong", KennelType.SMALL, LocalDate.of(2026, 12, 22), 3, StayStatus.BOOKED);
    when(stayRepository.findAllByOrderByIdAsc()).thenReturn(List.of(milo, bong));

    List<Stay> result = stayService.listStays("  milo  ", null);
    assertThat(result).hasSize(1);
    assertThat(result.get(0).getPetName()).isEqualTo("Milo");
  }

  @Test
  void listStays_rejectsInvalidStatusWith400() {
    assertThatThrownBy(() -> stayService.listStays(null, "INVALID"))
        .isInstanceOf(ApiException.class)
        .satisfies(ex -> assertThat(((ApiException) ex).getStatus()).isEqualTo(HttpStatus.BAD_REQUEST));
  }

  @Test
  void createStay_calculatesTotalPriceAndRejectsInvalidDatesAndFullCapacity() {
    when(stayRepository.countByCheckInDateAndKennelTypeAndStatus(
            LocalDate.of(2026, 12, 24), KennelType.LARGE, StayStatus.BOOKED))
        .thenReturn(0L);
    when(stayRepository.save(any(Stay.class))).thenAnswer(inv -> inv.getArgument(0));

    Stay created =
        stayService.createStay(
            new CreateStayRequest("Coco", "Le Minh", "LARGE", "2026-12-24", 3));
    assertThat(created.getTotalPrice()).isEqualTo(750_000);
    assertThat(created.getStatus()).isEqualTo(StayStatus.BOOKED);

    // Invalid calendar date 2026-02-31 -> 400
    assertThatThrownBy(
            () ->
                stayService.createStay(
                    new CreateStayRequest("Coco", "Le Minh", "SMALL", "2026-02-31", 2)))
        .isInstanceOf(ApiException.class)
        .satisfies(ex -> assertThat(((ApiException) ex).getStatus()).isEqualTo(HttpStatus.BAD_REQUEST));

    // Past date -> 400
    assertThatThrownBy(
            () ->
                stayService.createStay(
                    new CreateStayRequest("Coco", "Le Minh", "SMALL", "2026-12-19", 2)))
        .isInstanceOf(ApiException.class)
        .satisfies(ex -> assertThat(((ApiException) ex).getStatus()).isEqualTo(HttpStatus.BAD_REQUEST));

    // Full capacity -> 409
    when(stayRepository.countByCheckInDateAndKennelTypeAndStatus(
            LocalDate.of(2026, 12, 26), KennelType.SMALL, StayStatus.BOOKED))
        .thenReturn(4L);
    assertThatThrownBy(
            () ->
                stayService.createStay(
                    new CreateStayRequest("Coco", "Le Minh", "SMALL", "2026-12-26", 1)))
        .isInstanceOf(ApiException.class)
        .satisfies(ex -> assertThat(((ApiException) ex).getStatus()).isEqualTo(HttpStatus.CONFLICT));
  }

  @Test
  void cancelStay_blocksNonBookedWith409() {
    Stay cancelled = sampleStay(4L, "Kiki", KennelType.SMALL, LocalDate.of(2026, 12, 28), 1, StayStatus.CANCELLED);
    when(stayRepository.findById(4L)).thenReturn(Optional.of(cancelled));

    assertThatThrownBy(() -> stayService.cancelStay(4L))
        .isInstanceOf(ApiException.class)
        .satisfies(ex -> assertThat(((ApiException) ex).getStatus()).isEqualTo(HttpStatus.CONFLICT));
  }

  @Test
  void rescheduleStay_appliesFeeTiersCorrectlyAndBlocksThirdAttempt() {
    // 5 days before -> 0% fee
    Stay milo = sampleStay(1L, "Milo", KennelType.SMALL, LocalDate.of(2026, 12, 25), 2, StayStatus.BOOKED);
    when(stayRepository.findById(1L)).thenReturn(Optional.of(milo));
    when(stayRepository.countByCheckInDateAndKennelTypeAndStatus(
            LocalDate.of(2026, 12, 27), KennelType.SMALL, StayStatus.BOOKED))
        .thenReturn(0L);
    when(stayRepository.save(any(Stay.class))).thenAnswer(inv -> inv.getArgument(0));
    when(rescheduleLogRepository.findByStayIdOrderByIdAsc(1L))
        .thenReturn(List.of(new RescheduleLog(1L, LocalDate.of(2026, 12, 25), LocalDate.of(2026, 12, 27), 5, 0, LocalDate.of(2026, 12, 20))));

    RescheduleResponse resp1 = stayService.rescheduleStay(1L, new RescheduleRequest("2026-12-27"));
    assertThat(resp1.fee()).isEqualTo(0);
    assertThat(resp1.stay().getRescheduleCount()).isEqualTo(1);

    // 2 days before -> 15% fee (600,000 * 0.15 = 90,000)
    Stay bong = sampleStay(2L, "Bong", KennelType.SMALL, LocalDate.of(2026, 12, 22), 3, StayStatus.BOOKED);
    when(stayRepository.findById(2L)).thenReturn(Optional.of(bong));
    when(stayRepository.countByCheckInDateAndKennelTypeAndStatus(
            LocalDate.of(2026, 12, 29), KennelType.SMALL, StayStatus.BOOKED))
        .thenReturn(0L);
    when(rescheduleLogRepository.findByStayIdOrderByIdAsc(2L)).thenReturn(List.of());

    RescheduleResponse resp2 = stayService.rescheduleStay(2L, new RescheduleRequest("2026-12-29"));
    assertThat(resp2.fee()).isEqualTo(90_000);
    assertThat(resp2.stay().getTotalFee()).isEqualTo(90_000);

    // 0 days before -> 30% fee (500,000 * 0.30 = 150,000) and LARGE allowed on 2026-12-26
    Stay lucky = sampleStay(3L, "Lucky", KennelType.LARGE, LocalDate.of(2026, 12, 20), 2, StayStatus.BOOKED);
    when(stayRepository.findById(3L)).thenReturn(Optional.of(lucky));
    when(stayRepository.countByCheckInDateAndKennelTypeAndStatus(
            LocalDate.of(2026, 12, 26), KennelType.LARGE, StayStatus.BOOKED))
        .thenReturn(0L);
    when(rescheduleLogRepository.findByStayIdOrderByIdAsc(3L)).thenReturn(List.of());

    RescheduleResponse resp3 = stayService.rescheduleStay(3L, new RescheduleRequest("2026-12-26"));
    assertThat(resp3.fee()).isEqualTo(150_000);

    // 3rd reschedule -> 409
    milo.setRescheduleCount(2);
    assertThatThrownBy(() -> stayService.rescheduleStay(1L, new RescheduleRequest("2026-12-28")))
        .isInstanceOf(ApiException.class)
        .satisfies(ex -> assertThat(((ApiException) ex).getStatus()).isEqualTo(HttpStatus.CONFLICT));
  }

  @Test
  void completeStay_appliesPaw10WithCapAndRejectsInvalidOrShortStay() {
    // 3 nights SMALL (600,000) + 90,000 fee -> PAW10 discount 60,000 -> final 630,000
    Stay bong = sampleStay(2L, "Bong", KennelType.SMALL, LocalDate.of(2026, 12, 29), 3, StayStatus.BOOKED);
    bong.setTotalFee(90_000);
    when(stayRepository.findById(2L)).thenReturn(Optional.of(bong));
    when(stayRepository.save(any(Stay.class))).thenAnswer(inv -> inv.getArgument(0));

    Stay completed = stayService.completeStay(2L, new CompleteStayRequest("PAW10"));
    assertThat(completed.getStatus()).isEqualTo(StayStatus.COMPLETED);
    assertThat(completed.getDiscount()).isEqualTo(60_000);
    assertThat(completed.getFinalAmount()).isEqualTo(630_000);

    // Cap at 100,000 (6 nights LARGE = 1,500,000 -> 10% = 150,000 capped to 100,000)
    Stay bigStay = sampleStay(10L, "Rex", KennelType.LARGE, LocalDate.of(2026, 12, 24), 6, StayStatus.BOOKED);
    when(stayRepository.findById(10L)).thenReturn(Optional.of(bigStay));
    Stay capped = stayService.completeStay(10L, new CompleteStayRequest("PAW10"));
    assertThat(capped.getDiscount()).isEqualTo(100_000);
    assertThat(capped.getFinalAmount()).isEqualTo(1_400_000);

    // 1 night + PAW10 -> 400
    Stay shortStay = sampleStay(6L, "Su", KennelType.SMALL, LocalDate.of(2026, 12, 26), 1, StayStatus.BOOKED);
    when(stayRepository.findById(6L)).thenReturn(Optional.of(shortStay));
    assertThatThrownBy(() -> stayService.completeStay(6L, new CompleteStayRequest("PAW10")))
        .isInstanceOf(ApiException.class)
        .satisfies(ex -> assertThat(((ApiException) ex).getStatus()).isEqualTo(HttpStatus.BAD_REQUEST));

    // Invalid code -> 400
    assertThatThrownBy(() -> stayService.completeStay(6L, new CompleteStayRequest("WRONG")))
        .isInstanceOf(ApiException.class)
        .satisfies(ex -> assertThat(((ApiException) ex).getStatus()).isEqualTo(HttpStatus.BAD_REQUEST));
  }

  @Test
  void dailyReport_computesCapacityAndRevenueAndRejectsInvalidDate() {
    LocalDate date = LocalDate.of(2026, 12, 29);
    Stay bong = sampleStay(2L, "Bong", KennelType.SMALL, date, 3, StayStatus.COMPLETED);
    bong.setTotalFee(90_000);
    bong.setDiscount(60_000);
    bong.setFinalAmount(630_000);

    when(stayRepository.countByCheckInDateAndKennelTypeAndStatus(date, KennelType.SMALL, StayStatus.BOOKED))
        .thenReturn(1L);
    when(stayRepository.countByCheckInDateAndKennelTypeAndStatus(date, KennelType.LARGE, StayStatus.BOOKED))
        .thenReturn(0L);
    when(stayRepository.findByCheckInDateAndStatus(date, StayStatus.COMPLETED))
        .thenReturn(List.of(bong));

    DailyReportResponse report = reportService.getDailyReport("2026-12-29");
    assertThat(report.small().used()).isEqualTo(1);
    assertThat(report.small().available()).isEqualTo(3);
    assertThat(report.large().used()).isEqualTo(0);
    assertThat(report.large().available()).isEqualTo(4);
    assertThat(report.completedCount()).isEqualTo(1);
    assertThat(report.baseRevenue()).isEqualTo(600_000);
    assertThat(report.rescheduleFeeRevenue()).isEqualTo(90_000);
    assertThat(report.totalDiscount()).isEqualTo(60_000);
    assertThat(report.netRevenue()).isEqualTo(630_000);

    assertThatThrownBy(() -> reportService.getDailyReport(""))
        .isInstanceOf(ApiException.class)
        .satisfies(ex -> assertThat(((ApiException) ex).getStatus()).isEqualTo(HttpStatus.BAD_REQUEST));
  }
}
