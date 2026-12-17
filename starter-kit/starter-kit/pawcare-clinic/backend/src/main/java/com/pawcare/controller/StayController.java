package com.pawcare.controller;

import com.pawcare.dto.CompleteStayRequest;
import com.pawcare.dto.CreateStayRequest;
import com.pawcare.dto.RescheduleRequest;
import com.pawcare.dto.RescheduleResponse;
import com.pawcare.entity.RescheduleLog;
import com.pawcare.entity.Stay;
import com.pawcare.service.StayService;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/stays")
public class StayController {

  private final StayService stayService;

  public StayController(StayService stayService) {
    this.stayService = stayService;
  }

  @GetMapping
  public List<Stay> listStays(
      @RequestParam(name = "petName", required = false) String petName,
      @RequestParam(name = "status", required = false) String status) {
    return stayService.listStays(petName, status);
  }

  @PostMapping
  public ResponseEntity<Stay> createStay(@RequestBody CreateStayRequest request) {
    Stay created = stayService.createStay(request);
    return ResponseEntity.status(HttpStatus.CREATED).body(created);
  }

  @PostMapping("/{id}/cancel")
  public Stay cancelStay(@PathVariable("id") Long id) {
    return stayService.cancelStay(id);
  }

  @PostMapping("/{id}/reschedule")
  public RescheduleResponse rescheduleStay(
      @PathVariable("id") Long id, @RequestBody RescheduleRequest request) {
    return stayService.rescheduleStay(id, request);
  }

  @GetMapping("/{id}/reschedules")
  public List<RescheduleLog> getRescheduleHistory(@PathVariable("id") Long id) {
    return stayService.getRescheduleHistory(id);
  }

  @PostMapping("/{id}/complete")
  public Stay completeStay(
      @PathVariable("id") Long id,
      @RequestBody(required = false) CompleteStayRequest request) {
    return stayService.completeStay(id, request);
  }
}
