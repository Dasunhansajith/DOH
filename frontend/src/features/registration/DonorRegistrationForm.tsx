import { useMemo, useState } from 'react';
import { Link } from 'react-router-dom';
import {
  AlertCircle,
  ArrowRight,
  CalendarClock,
  Check,
  CheckCircle2,
  Clock3,
  Download,
  Loader2,
  Lock,
  QrCode,
  ShieldCheck,
} from 'lucide-react';
import { Button, buttonBaseClass, buttonSizes, buttonVariants } from '@/components/common/Button';
import {
  PRIVACY_CONSENT_CONFIG,
  REGISTRATION_STATUS_CONFIG,
} from '@/data/registrationConfig';
import { usePublicEvent } from '@/features/public/PublicEventContext';
import { PersonalInformationFields } from '@/features/registration/PersonalInformationFields';
import { RegistrationStatusNotice } from '@/features/registration/RegistrationStatusNotice';
import { StudentInformationFields } from '@/features/registration/StudentInformationFields';
import {
  RegistrationSubmissionError,
  submitDonorRegistration,
  type DonorRegistrationApiResponse,
} from '@/features/registration/registrationApi';
import {
  INITIAL_REGISTRATION_VALUES,
  validateRegistrationField,
  validateRegistrationForm,
  type DonorRegistrationErrors,
  type DonorRegistrationField,
  type DonorRegistrationFormValues,
} from '@/features/registration/registrationValidation';
import { cn } from '@/utils/cn';

const FIELD_INPUT_IDS: Partial<Record<DonorRegistrationField, string>> = {
  fullName: 'reg-fullName',
  email: 'reg-email',
  phone: 'reg-phone',
  dateOfBirth: 'reg-dob',
  age: 'reg-age',
  bloodGroup: 'reg-bloodGroup',
  studentId: 'reg-studentId',
  faculty: 'reg-faculty',
  academicYear: 'reg-academicYear',
  semester: 'reg-semester',
  consentAccepted: 'reg-consentAccepted',
};

function formatSlotWindow(startIso: string, endIso: string): string {
  try {
    const start = new Date(startIso);
    const end = new Date(endIso);
    const dateFormatter = new Intl.DateTimeFormat('en-LK', {
      dateStyle: 'medium',
      timeZone: 'Asia/Colombo',
    });
    const timeFormatter = new Intl.DateTimeFormat('en-LK', {
      timeStyle: 'short',
      timeZone: 'Asia/Colombo',
    });
    return `${dateFormatter.format(start)} · ${timeFormatter.format(start)} – ${timeFormatter.format(end)}`;
  } catch {
    return `${startIso} – ${endIso}`;
  }
}

function formatConfirmedEventDate(
  eventDate: string | null,
  timeZone?: string | null,
): string | null {
  if (!eventDate) {
    return null;
  }
  try {
    const parsed = new Date(`${eventDate}T00:00:00Z`);
    if (Number.isNaN(parsed.getTime())) {
      return eventDate;
    }
    return new Intl.DateTimeFormat('en-US', {
      weekday: 'long',
      year: 'numeric',
      month: 'long',
      day: 'numeric',
      timeZone: timeZone || 'Asia/Colombo',
    }).format(parsed);
  } catch {
    return eventDate;
  }
}

/**
 * Connected Modern Bento Donor Registration Form (`POST /api/registrations`).
 * Preserves existing Bento UI, validation rules, and animations without any client persistence.
 */
export function DonorRegistrationForm() {
  const { event: liveEvent, loading: eventLoading } = usePublicEvent();
  const isRegistrationOpen = liveEvent
    ? liveEvent.registrationCurrentlyOpen
    : REGISTRATION_STATUS_CONFIG.isOpen;

  const [values, setValues] = useState<DonorRegistrationFormValues>(INITIAL_REGISTRATION_VALUES);
  const [errors, setErrors] = useState<DonorRegistrationErrors>({});
  const [isSubmitting, setIsSubmitting] = useState(false);
  const [submissionError, setSubmissionError] = useState<string | null>(null);
  const [submittedResult, setSubmittedResult] = useState<DonorRegistrationApiResponse | null>(null);

  const stepProgress = useMemo(() => {
    const personalReady =
      !validateRegistrationField('fullName', values) &&
      !validateRegistrationField('email', values) &&
      !validateRegistrationField('phone', values) &&
      !validateRegistrationField(values.ageOrDobMode === 'dob' ? 'dateOfBirth' : 'age', values);

    const studentReady =
      !validateRegistrationField('studentId', values) &&
      !validateRegistrationField('faculty', values) &&
      !validateRegistrationField('academicYear', values) &&
      !validateRegistrationField('semester', values);

    const consentReady = !validateRegistrationField('consentAccepted', values);

    return [
      { id: '01', label: 'Personal', ready: personalReady },
      { id: '02', label: 'Student', ready: studentReady },
      { id: '03', label: 'Consent', ready: consentReady },
    ] as const;
  }, [values]);

  const completedSteps = stepProgress.filter((s) => s.ready).length;

  const handleFieldChange = <K extends DonorRegistrationField>(
    field: K,
    value: DonorRegistrationFormValues[K],
  ) => {
    if (submissionError) setSubmissionError(null);
    const nextValues: DonorRegistrationFormValues = { ...values, [field]: value };
    setValues(nextValues);

    if (field === 'ageOrDobMode') {
      setErrors((prev) => {
        const next = { ...prev };
        delete next.dateOfBirth;
        delete next.age;
        return next;
      });
      return;
    }

    if (field === 'isStudentRegistrant' && value === false) {
      setErrors((prev) => {
        const next = { ...prev };
        delete next.studentId;
        delete next.faculty;
        delete next.academicYear;
        delete next.semester;
        return next;
      });
      return;
    }

    if (errors[field]) {
      const nextErr = validateRegistrationField(field, nextValues);
      setErrors((prev) => ({ ...prev, [field]: nextErr }));
    }
  };

  const handleFieldBlur = (field: DonorRegistrationField) => {
    const fieldError = validateRegistrationField(field, values);
    setErrors((prev) => ({ ...prev, [field]: fieldError }));
  };

  const focusFirstErrorField = (formErrors: DonorRegistrationErrors) => {
    const firstInvalidField = (Object.keys(formErrors) as DonorRegistrationField[])[0];
    if (!firstInvalidField) return;
    const targetId = FIELD_INPUT_IDS[firstInvalidField];
    if (targetId) {
      const el = document.getElementById(targetId);
      el?.scrollIntoView({ behavior: 'smooth', block: 'center' });
      el?.focus({ preventScroll: true });
    }
  };

  const handleFormSubmit = async (event: React.FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    if (!isRegistrationOpen || eventLoading || isSubmitting) return;

    setSubmissionError(null);
    const formErrors = validateRegistrationForm(values);
    setErrors(formErrors);

    if (Object.keys(formErrors).length > 0) {
      focusFirstErrorField(formErrors);
      return;
    }

    setIsSubmitting(true);
    try {
      const result = await submitDonorRegistration(values);
      setSubmittedResult(result);
    } catch (error) {
      if (error instanceof RegistrationSubmissionError) {
        if (Object.keys(error.fieldErrors).length > 0) {
          setErrors((prev) => ({ ...prev, ...error.fieldErrors }));
          focusFirstErrorField(error.fieldErrors);
        }
        setSubmissionError(error.message);
      } else {
        setSubmissionError('An unexpected error occurred while submitting your registration.');
      }
    } finally {
      setIsSubmitting(false);
    }
  };

  const handleResetSuccess = () => {
    setValues(INITIAL_REGISTRATION_VALUES);
    setErrors({});
    setSubmissionError(null);
    setSubmittedResult(null);
  };

  const handleDownloadQrTicket = () => {
    if (!submittedResult?.qrCodeDataUrl.startsWith('data:image/png;base64,')) {
      return;
    }

    const base64Data = submittedResult.qrCodeDataUrl.slice('data:image/png;base64,'.length);
    const binaryString = window.atob(base64Data);
    const bytes = new Uint8Array(binaryString.length);
    for (let i = 0; i < binaryString.length; i += 1) {
      bytes[i] = binaryString.charCodeAt(i);
    }

    const blob = new Blob([bytes], { type: 'image/png' });
    const objectUrl = URL.createObjectURL(blob);
    const link = document.createElement('a');
    link.href = objectUrl;
    link.download = `drops-of-hope-2027-ticket-${submittedResult.ticketId.slice(0, 8)}.png`;
    document.body.appendChild(link);
    link.click();
    document.body.removeChild(link);
    URL.revokeObjectURL(objectUrl);
  };

  if (submittedResult) {
    const isPendingSlot = submittedResult.registrationStatus === 'PENDING_SLOT';
    const isConfirmed = submittedResult.registrationStatus === 'CONFIRMED';

    return (
      <div
        role="status"
        aria-live="polite"
        className="rounded-3xl border border-[#171717]/8 bg-white p-5 shadow-[0_14px_40px_-24px_rgba(23,23,23,0.12)] sm:p-10"
      >
        <div className="flex flex-col items-start gap-6">
          <span className="inline-flex h-14 w-14 items-center justify-center rounded-2xl bg-[#C8102E]/10 text-[#C8102E]">
            <CheckCircle2 className="h-7 w-7" aria-hidden="true" />
          </span>

          <div className="space-y-2.5">
            <p className="text-[11px] font-bold tracking-[0.22em] text-[#C8102E] uppercase">
              DROPS OF HOPE 2027 &middot; REGISTRATION RECORDED
            </p>
            <h2 className="font-display text-2xl font-extrabold tracking-[-0.02em] text-[#171717] sm:text-3xl">
              {isPendingSlot
                ? 'Registration Received'
                : isConfirmed
                  ? 'Registration Confirmed'
                  : 'Waitlist Recorded'}
            </h2>
            <p className="max-w-xl text-sm leading-relaxed text-[#4A4A4A] sm:text-base">
              {isPendingSlot
                ? 'Registration successful! Your donation time slot will be assigned and shared with you later.'
                : submittedResult.confirmationMessage}
            </p>
          </div>

          {/* Digital Donor QR Pass */}
          <div className="w-full rounded-2xl border border-[#171717]/10 bg-[#FAF9F7] p-4 sm:p-6">
            <div className="flex flex-col gap-5 sm:flex-row sm:items-center">
              <div className="mx-auto shrink-0 rounded-2xl border border-[#171717]/10 bg-white p-3 shadow-xs sm:mx-0">
                <img
                  src={submittedResult.qrCodeDataUrl}
                  alt="Drops of Hope 2027 Donor QR Pass"
                  width={176}
                  height={176}
                  className="h-40 w-40 max-w-full object-contain min-[360px]:h-44 min-[360px]:w-44"
                />
              </div>

              <div className="flex min-w-0 flex-1 flex-col justify-between gap-4">
                <div className="space-y-2">
                  <div className="flex items-center gap-2">
                    <QrCode className="h-4 w-4 text-[#C8102E]" aria-hidden="true" />
                    <span className="text-[11px] font-bold tracking-[0.18em] text-[#C8102E] uppercase">
                      OFFICIAL DONOR QR PASS
                    </span>
                  </div>
                  <p className="text-sm font-semibold text-[#171717]">
                    Save or download this QR ticket for event check-in.
                  </p>
                  <p className="text-xs leading-relaxed text-[#666666]">
                    Your pass holds only a secure verification link — no personal information is
                    embedded inside the QR code.
                  </p>
                </div>

                <div className="space-y-2 border-t border-[#171717]/8 pt-3 text-xs">
                  <div className="flex flex-wrap items-center justify-between gap-2">
                    <span className="font-bold tracking-[0.16em] text-[#666666] uppercase">
                      TICKET ID
                    </span>
                    <span className="font-mono font-semibold break-all text-[#171717]">
                      {submittedResult.ticketId}
                    </span>
                  </div>
                  <div className="flex flex-wrap items-center justify-between gap-2">
                    <span className="font-bold tracking-[0.16em] text-[#666666] uppercase">
                      TICKET STATUS
                    </span>
                    <span className="rounded-full bg-[#171717]/6 px-2.5 py-0.5 text-[11px] font-bold tracking-wide text-[#171717]">
                      {submittedResult.ticketStatus}
                    </span>
                  </div>
                </div>

                <div>
                  <Button
                    type="button"
                    variant="primary"
                    size="sm"
                    onClick={handleDownloadQrTicket}
                    className="w-full sm:w-auto"
                  >
                    <Download className="h-4 w-4" aria-hidden="true" />
                    Download QR Ticket
                  </Button>
                </div>
              </div>
            </div>
          </div>

          <div className="w-full space-y-4 rounded-2xl border border-[#171717]/10 bg-[#FAF9F7] p-5">
            <div className="flex flex-wrap items-center justify-between gap-2 border-b border-[#171717]/8 pb-3">
              <span className="text-[11px] font-bold tracking-[0.18em] text-[#666666] uppercase">
                REFERENCE ID
              </span>
              <span className="font-mono text-xs font-semibold break-all text-[#171717]">
                {submittedResult.registrationId}
              </span>
            </div>

            <div className="flex flex-wrap items-center justify-between gap-2">
              <span className="text-[11px] font-bold tracking-[0.18em] text-[#666666] uppercase">
                STATUS
              </span>
              <span className="inline-flex items-center gap-1.5 rounded-full bg-[#C8102E]/10 px-3 py-1 text-xs font-bold tracking-wide text-[#C8102E]">
                {submittedResult.registrationStatus}
              </span>
            </div>

            {isConfirmed && submittedResult.assignedTimeSlot ? (
              <div className="space-y-3 border-t border-[#171717]/8 pt-3.5">
                <div className="flex items-start gap-3">
                  <CalendarClock
                    className="mt-0.5 h-4 w-4 shrink-0 text-[#C8102E]"
                    aria-hidden="true"
                  />
                  <div className="space-y-0.5">
                    <p className="text-[11px] font-bold tracking-[0.18em] text-[#666666] uppercase">
                      ASSIGNED TIME SLOT
                    </p>
                    <p className="font-display text-sm font-bold text-[#171717]">
                      {submittedResult.assignedTimeSlot.slotLabel || 'Assigned Campaign Window'}
                    </p>
                    <p className="text-xs text-[#666666]">
                      {formatSlotWindow(
                        submittedResult.assignedTimeSlot.startTime,
                        submittedResult.assignedTimeSlot.endTime,
                      )}
                    </p>
                  </div>
                </div>

                {submittedResult.eventDate || submittedResult.venue ? (
                  <div className="rounded-xl border border-[#171717]/8 bg-[#FAF9F7] px-3.5 py-2.5 text-xs text-[#4A4A4A]">
                    {submittedResult.eventDate ? (
                      <p>
                        <span className="font-bold text-[#171717]">Event Date:</span>{' '}
                        {formatConfirmedEventDate(
                          submittedResult.eventDate,
                          submittedResult.eventTimeZone,
                        )}
                      </p>
                    ) : null}
                    {submittedResult.venue ? (
                      <p className="mt-0.5">
                        <span className="font-bold text-[#171717]">Venue:</span>{' '}
                        {submittedResult.venue}
                        {submittedResult.venueAddress &&
                        submittedResult.venueAddress !== submittedResult.venue
                          ? ` — ${submittedResult.venueAddress}`
                          : ''}
                      </p>
                    ) : null}
                  </div>
                ) : null}
              </div>
            ) : submittedResult.registrationStatus === 'WAITLISTED' ? (
              <div className="flex items-start gap-3 border-t border-[#171717]/8 pt-3.5">
                <Clock3
                  className="mt-0.5 h-4 w-4 shrink-0 text-[#B45309]"
                  aria-hidden="true"
                />
                <div className="space-y-0.5">
                  <p className="text-[11px] font-bold tracking-[0.18em] text-[#666666] uppercase">
                    WAITLIST STATUS
                  </p>
                  <p className="font-display text-sm font-bold text-[#B45309]">Waitlisted</p>
                  <p className="text-xs text-[#666666]">
                    All active appointment slots are currently full. You are recorded on the
                    waitlist and will be notified if seats open.
                  </p>
                </div>
              </div>
            ) : isPendingSlot ? (
              <div className="flex items-start gap-3 border-t border-[#171717]/8 pt-3.5">
                <CalendarClock
                  className="mt-0.5 h-4 w-4 shrink-0 text-[#666666]"
                  aria-hidden="true"
                />
                <div className="space-y-0.5">
                  <p className="text-[11px] font-bold tracking-[0.18em] text-[#666666] uppercase">
                    DONATION TIME SLOT
                  </p>
                  <p className="text-xs text-[#4A4A4A]">
                    Your donation time slot will be shared later.
                  </p>
                </div>
              </div>
            ) : null}
          </div>

          <div className="flex w-full flex-col gap-3 border-t border-[#171717]/8 pt-5 sm:flex-row sm:items-center sm:justify-between">
            <Link
              to="/"
              className={cn(
                buttonBaseClass,
                buttonVariants.secondary,
                buttonSizes.md,
                'w-full justify-center sm:w-auto',
              )}
            >
              Back to Home
            </Link>
            <Button
              type="button"
              variant="secondary"
              size="md"
              onClick={handleResetSuccess}
              className="w-full justify-center sm:w-auto"
            >
              Register Another Donor
            </Button>
          </div>
        </div>
      </div>
    );
  }

  return (
    <form onSubmit={handleFormSubmit} noValidate className="space-y-6">
      {/* Top Form Header Card */}
      <div className="rounded-3xl border border-[#171717]/8 bg-white p-6 shadow-[0_14px_40px_-24px_rgba(23,23,23,0.12)] sm:p-7">
        <div className="flex flex-col gap-5 sm:flex-row sm:items-end sm:justify-between">
          <div className="space-y-1.5">
            <p className="text-[11px] font-bold tracking-[0.22em] text-[#C8102E] uppercase">
              FCSC &mdash; SLIIT CAMPAIGN INTAKE
            </p>
            <h2 className="font-display text-2xl font-extrabold tracking-[-0.02em] text-[#171717] sm:text-3xl">
              Donor Registration &mdash; 2027
            </h2>
            <p className="text-sm leading-relaxed text-[#666666]">
              Every drop counts. Take the first step toward making a difference.
            </p>
          </div>

          <div className="shrink-0 rounded-2xl border border-[#171717]/8 bg-[#FAF9F7] px-3.5 py-2 text-left sm:text-right">
            <p className="text-[10px] font-bold tracking-[0.18em] text-[#666666] uppercase">
              READINESS
            </p>
            <p className="font-display text-base font-bold text-[#171717] tabular-nums">
              {completedSteps} <span className="text-xs font-medium text-[#666666]">/ 3 steps</span>
            </p>
          </div>
        </div>

        {/* Live Interactive Stepper Pills */}
        <div
          aria-label="Form completion progress"
          className="mt-5 grid grid-cols-3 gap-1.5 border-t border-[#171717]/8 pt-4 sm:gap-2"
        >
          {stepProgress.map((step) => (
            <div
              key={step.id}
              className={cn(
                'flex min-w-0 items-center gap-1.5 rounded-xl border px-2 py-2 text-[11px] font-semibold transition-all duration-200 sm:gap-2 sm:px-3 sm:text-xs',
                step.ready
                  ? 'border-[#C8102E]/25 bg-[#C8102E]/[0.06] text-[#C8102E]'
                  : 'border-[#171717]/8 bg-[#FAF9F7] text-[#666666]',
              )}
            >
              <span
                className={cn(
                  'inline-flex h-5 w-5 shrink-0 items-center justify-center rounded-full text-[10px] font-bold transition-colors',
                  step.ready ? 'bg-[#C8102E] text-white' : 'bg-white text-[#171717] shadow-2xs',
                )}
              >
                {step.ready ? <Check className="h-3 w-3" aria-hidden="true" /> : step.id}
              </span>
              <span className="truncate">{step.label}</span>
            </div>
          ))}
        </div>
      </div>

      {/* Registration Availability Banner (hidden when open) */}
      <RegistrationStatusNotice />

      {/* Section 01: Personal Information */}
      <PersonalInformationFields
        values={values}
        errors={errors}
        onFieldChange={handleFieldChange}
        onFieldBlur={handleFieldBlur}
      />

      {/* Section 02: Student Information */}
      <StudentInformationFields
        values={values}
        errors={errors}
        onFieldChange={handleFieldChange}
        onFieldBlur={handleFieldBlur}
      />

      {/* Section 03: Privacy Notice & Required Consent */}
      <div className="reg-form-section rounded-3xl border border-[#171717]/8 bg-white p-5 shadow-[0_14px_40px_-24px_rgba(23,23,23,0.12)] sm:p-7">
        <div className="mb-4 flex items-center gap-2.5 border-b border-[#171717]/8 pb-4">
          <span className="inline-flex h-7 w-7 items-center justify-center rounded-lg bg-[#C8102E]/10 font-display text-xs font-bold text-[#C8102E]">
            03
          </span>
          <h3 className="font-display text-sm font-bold tracking-[0.06em] text-[#171717] uppercase">
            Privacy &amp; Consent
          </h3>
        </div>

        <div className="space-y-4">
          <div className="rounded-2xl border border-[#171717]/8 bg-[#FAF9F7] px-4 py-3.5 sm:px-5">
            <div className="flex items-start gap-3">
              <ShieldCheck className="mt-0.5 h-4 w-4 shrink-0 text-[#C8102E]" aria-hidden="true" />
              <div className="space-y-1">
                <p className="text-[11px] font-bold tracking-[0.16em] text-[#171717] uppercase">
                  {PRIVACY_CONSENT_CONFIG.noticeTitle}
                </p>
                <p className="text-xs leading-relaxed text-[#666666]">
                  {PRIVACY_CONSENT_CONFIG.noticeBody}
                </p>
              </div>
            </div>
          </div>

          <div className="space-y-1.5">
            <label
              htmlFor="reg-consentAccepted"
              className="flex cursor-pointer items-start gap-3 rounded-2xl border border-[#171717]/12 bg-[#FAF9F7]/45 p-4 transition-all duration-200 hover:border-[#C8102E]/40 hover:bg-white"
            >
              <input
                id="reg-consentAccepted"
                name="consentAccepted"
                type="checkbox"
                checked={values.consentAccepted}
                onChange={(e) => {
                  const checked = e.target.checked;
                  if (submissionError) setSubmissionError(null);
                  const next = { ...values, consentAccepted: checked };
                  setValues(next);
                  setErrors((prev) => ({
                    ...prev,
                    consentAccepted: validateRegistrationField('consentAccepted', next),
                  }));
                }}
                aria-required="true"
                aria-invalid={Boolean(errors.consentAccepted)}
                aria-describedby={errors.consentAccepted ? 'reg-consentAccepted-error' : undefined}
                className="mt-0.5 h-4 w-4 shrink-0 rounded border-[#171717]/30 text-[#C8102E] accent-[#C8102E] focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-[#C8102E]"
              />
              <span className="text-xs leading-relaxed text-[#171717] sm:text-[13px]">
                {PRIVACY_CONSENT_CONFIG.consentLabel}{' '}
                <span aria-hidden="true" className="font-bold text-[#C8102E]">
                  *
                </span>
              </span>
            </label>

            {errors.consentAccepted ? (
              <p
                id="reg-consentAccepted-error"
                role="alert"
                className="text-xs font-medium text-[#C8102E]"
              >
                {errors.consentAccepted}
              </p>
            ) : null}
          </div>
        </div>
      </div>

      {/* API Error Feedback */}
      {submissionError ? (
        <div
          role="alert"
          className="flex items-start gap-3 rounded-2xl border border-[#C8102E]/30 bg-white px-5 py-4 text-xs text-[#171717] shadow-sm"
        >
          <AlertCircle className="mt-0.5 h-4 w-4 shrink-0 text-[#C8102E]" aria-hidden="true" />
          <p className="leading-relaxed font-medium">{submissionError}</p>
        </div>
      ) : null}

      {/* Form Actions Bar */}
      <div className="reg-form-section flex flex-col gap-3 rounded-3xl border border-[#171717]/8 bg-white p-5 shadow-[0_14px_40px_-24px_rgba(23,23,23,0.12)] sm:flex-row sm:items-center sm:justify-between sm:p-6">
        <p className="text-xs leading-relaxed text-[#666666]">
          Appointment time slots are assigned automatically by the campaign system.
        </p>

        <Button
          type="submit"
          variant="primary"
          size="lg"
          disabled={!isRegistrationOpen || eventLoading || isSubmitting}
          aria-busy={isSubmitting}
          className="w-full shrink-0 px-8 sm:w-auto"
        >
          {!isRegistrationOpen ? (
            <Lock className="h-4 w-4" aria-hidden="true" />
          ) : isSubmitting ? (
            <Loader2 className="h-4 w-4 animate-spin" aria-hidden="true" />
          ) : null}
          <span>
            {!isRegistrationOpen
              ? 'Registration Closed'
              : isSubmitting
                ? 'Submitting...'
                : 'Submit Registration'}
          </span>
          {isRegistrationOpen && !isSubmitting ? (
            <ArrowRight className="h-4 w-4" aria-hidden="true" />
          ) : null}
        </Button>
      </div>
    </form>
  );
}
