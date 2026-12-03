package com.example.eduhub.enrollment.dto;

import java.time.LocalDate;
import java.util.List;

/** 회차 명단 (FR-08). confirmed는 확정·수료자(신청순), waiting은 대기자(대기 순번 순). */
public record RosterResponse(
    Long sessionId,
    Long courseId,
    String courseTitle,
    LocalDate startDate,
    String place,
    int capacity,
    List<RosterEntry> confirmed,
    List<RosterEntry> waiting) {}
