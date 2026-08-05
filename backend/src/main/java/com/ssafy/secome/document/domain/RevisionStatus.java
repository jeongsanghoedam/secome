package com.ssafy.secome.document.domain;

// PENDING -> PROCESSING -> COMPLETED/FAILED, COMPLETED -> APPLIED/REJECTED
public enum RevisionStatus {
    PENDING,
    PROCESSING,
    COMPLETED,
    FAILED,
    APPLIED,
    REJECTED
}
