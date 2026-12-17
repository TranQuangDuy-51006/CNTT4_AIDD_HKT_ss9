package com.pawcare.service;

import com.pawcare.exception.ApiException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import org.springframework.http.HttpStatus;

public final class DateParser {
  private static final DateTimeFormatter STRICT_DATE_FORMATTER =
      DateTimeFormatter.ofPattern("uuuu-MM-dd").withResolverStyle(ResolverStyle.STRICT);

  private DateParser() {}

  public static LocalDate parseStrictDate(String rawValue, String fieldName) {
    if (rawValue == null || rawValue.trim().isEmpty()) {
      throw new ApiException(HttpStatus.BAD_REQUEST, fieldName + " is required (YYYY-MM-DD)");
    }
    String trimmed = rawValue.trim();
    try {
      return LocalDate.parse(trimmed, STRICT_DATE_FORMATTER);
    } catch (DateTimeParseException ex) {
      throw new ApiException(
          HttpStatus.BAD_REQUEST,
          fieldName + " must be a valid calendar date in YYYY-MM-DD format");
    }
  }
}
