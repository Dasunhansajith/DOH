import { useMemo, useState } from 'react';
import { Check, CheckCircle2, Lock, ShieldCheck, Sparkles } from 'lucide-react';
import { Button } from '@/components/common/Button';
import {
  PRIVACY_CONSENT_CONFIG,
  REGISTRATION_STATUS_CONFIG,
} from '@/data/registrationConfig';
import { PersonalInformationFields } from '@/features/registration/PersonalInformationFields';
import { RegistrationStatusNotice } from '@/features/registration/RegistrationStatusNotice';
import { StudentInformationFields } from '@/features/registration/StudentInformationFields';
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

/**
 * Step 08 Modern Bento Donor Registration Form (Frontend Preview & Validation Only).
 * Does not persist values to storage/cookies or transmit data to any backend API.
 */
export function DonorRegistrationForm() {
  const [values, setValues] = useState<DonorRegistrationFormValues>(INITIAL_REGISTRATION_VALUES);
  const [errors, setErrors] = useState<DonorRegistrationErrors>({});
  const [previewValidated, setPreviewValidated] = useState(false);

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
    setPreviewValidated(false);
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

  const handleValidatePreview = () => {
    const formErrors = validateRegistrationForm(values);
    setErrors(formErrors);

    const firstInvalidField = (Object.keys(formErrors) as DonorRegistrationField[])[0];
    if (firstInvalidField) {
      setPreviewValidated(false);
      const targetId = FIELD_INPUT_IDS[firstInvalidField];
      if (targetId) {
        const el = document.getElementById(targetId);
        el?.scrollIntoView({ behavior: 'smooth', block: 'center' });
        el?.focus({ preventScroll: true });
      }
      return;
    }

    setPreviewValidated(true);
  };

  const handleFormSubmit = (event: React.FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    if (!REGISTRATION_STATUS_CONFIG.isOpen) {
      handleValidatePreview();
    }
  };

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
          className="mt-5 grid grid-cols-3 gap-2 border-t border-[#171717]/8 pt-4"
        >
          {stepProgress.map((step) => (
            <div
              key={step.id}
              className={cn(
                'flex items-center gap-2 rounded-xl border px-3 py-2 text-xs font-semibold transition-all duration-200',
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

      {/* Registration Availability Banner */}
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

      {/* Section 03: Privacy Notice Placeholder & Required Consent */}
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
                  setPreviewValidated(false);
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

      {/* Non-Persistent Preview Validation Result */}
      {previewValidated ? (
        <div
          role="status"
          aria-live="polite"
          className="flex items-start gap-3 rounded-2xl border border-[#C8102E]/20 bg-white px-5 py-4 text-xs text-[#171717] shadow-sm"
        >
          <CheckCircle2 className="mt-0.5 h-4 w-4 shrink-0 text-[#C8102E]" aria-hidden="true" />
          <p className="leading-relaxed">
            <strong className="font-semibold">All fields pass format checks.</strong> No
            information was saved or transmitted — official 2027 registration submissions remain
            disabled until campaign opening confirmation.
          </p>
        </div>
      ) : null}

      {/* Form Actions Bar */}
      <div className="reg-form-section flex flex-col gap-3 rounded-3xl border border-[#171717]/8 bg-white p-5 shadow-[0_14px_40px_-24px_rgba(23,23,23,0.12)] sm:flex-row sm:items-center sm:justify-between sm:p-6">
        <Button
          type="button"
          variant="secondary"
          size="md"
          onClick={handleValidatePreview}
          className="w-full sm:w-auto"
        >
          <Sparkles className="h-3.5 w-3.5 text-[#C8102E]" aria-hidden="true" />
          <span>Preview Validation</span>
        </Button>

        <div className="flex flex-col items-stretch sm:items-end">
          <Button
            type="submit"
            variant="primary"
            size="lg"
            disabled={!REGISTRATION_STATUS_CONFIG.isOpen}
            aria-disabled={!REGISTRATION_STATUS_CONFIG.isOpen}
            aria-describedby="reg-submit-status-hint"
            className="w-full px-8 sm:w-auto"
          >
            {!REGISTRATION_STATUS_CONFIG.isOpen ? (
              <Lock className="h-4 w-4" aria-hidden="true" />
            ) : null}
            <span>Submit Registration</span>
          </Button>
          <p
            id="reg-submit-status-hint"
            className="mt-1.5 text-center text-[11px] font-medium text-[#666666] sm:text-right"
          >
            Disabled until 2027 registration officially opens.
          </p>
        </div>
      </div>
    </form>
  );
}
