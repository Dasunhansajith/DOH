package lk.doh.admin;

import lk.doh.entity.DonorRegistration;
import lk.doh.entity.QrTicket;

/**
 * Internal joined projection of a persisted {@link DonorRegistration} and its optional {@link QrTicket}.
 */
public record AdminDonorRowResult(DonorRegistration registration, QrTicket ticket) {}

