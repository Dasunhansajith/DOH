import { Calendar, Droplets, Mail, Phone, User } from 'lucide-react';
import { BLOOD_GROUP_OPTIONS, PRIVACY_CONSENT_CONFIG } from '@/data/registrationConfig';
import {
  FormFieldShell,
  LeadingIconBox,
  RegistrationSelect,
  getFieldControlClasses,
} from '@/features/registration/FormFieldPrimitives';
import type {
  AgeOrDobMode,
  DonorRegistrationErrors,
  DonorRegistrationField,
  DonorRegistrationFormValues,
} from '@/features/registration/registrationValidation';
import { cn } from '@/utils/cn';

interface PersonalInformationFieldsProps {
  values: DonorRegistrationFormValues;
  errors: DonorRegistrationErrors;
  onFieldChange: <K extends DonorRegistrationField>(
    field: K,
    value: DonorRegistrationFormValues[K],
  ) => void;
  onFieldBlur: (field: DonorRegistrationField) => void;
}

/**
 * Step 08 Section 01: Modern Bento Personal Information Card.
 */
export function PersonalInformationFields({
  values,
  errors,
  onFieldChange,
  onFieldBlur,
}: PersonalInformationFieldsProps) {
  const handleModeSwitch = (mode: AgeOrDobMode) => {
    onFieldChange('ageOrDobMode', mode);
  };

  return (
    <fieldset className="reg-form-section rounded-3xl border border-[#171717]/8 bg-white p-5 shadow-[0_14px_40px_-24px_rgba(23,23,23,0.12)] sm:p-7">
      <div className="mb-5 flex flex-wrap items-center justify-between gap-2 border-b border-[#171717]/8 pb-4">
        <div className="flex items-center gap-2.5">
          <span className="inline-flex h-7 w-7 items-center justify-center rounded-lg bg-[#C8102E]/10 font-display text-xs font-bold text-[#C8102E]">
            01
          </span>
          <legend className="font-display text-sm font-bold tracking-[0.06em] text-[#171717] uppercase">
            Personal Information
          </legend>
        </div>
        <span className="text-[11px] font-medium text-[#666666]">Required *</span>
      </div>

      <div className="grid grid-cols-1 gap-5 sm:grid-cols-2">
        {/* Full Name */}
        <div className="sm:col-span-2">
          <FormFieldShell id="reg-fullName" label="Full Name" required error={errors.fullName}>
            <LeadingIconBox icon={<User className="h-4 w-4" />}>
              <input
                id="reg-fullName"
                name="fullName"
                type="text"
                autoComplete="name"
                placeholder="e.g. Kasun Perera"
                value={values.fullName}
                onChange={(e) => onFieldChange('fullName', e.target.value)}
                onBlur={() => onFieldBlur('fullName')}
                aria-required="true"
                aria-invalid={Boolean(errors.fullName)}
                aria-describedby={errors.fullName ? 'reg-fullName-error' : undefined}
                className={getFieldControlClasses(Boolean(errors.fullName), true)}
              />
            </LeadingIconBox>
          </FormFieldShell>
        </div>

        {/* Email Address */}
        <FormFieldShell id="reg-email" label="Email Address" required error={errors.email}>
          <LeadingIconBox icon={<Mail className="h-4 w-4" />}>
            <input
              id="reg-email"
              name="email"
              type="email"
              autoComplete="email"
              placeholder="e.g. kasun@example.com"
              value={values.email}
              onChange={(e) => onFieldChange('email', e.target.value)}
              onBlur={() => onFieldBlur('email')}
              aria-required="true"
              aria-invalid={Boolean(errors.email)}
              aria-describedby={errors.email ? 'reg-email-error' : undefined}
              className={getFieldControlClasses(Boolean(errors.email), true)}
            />
          </LeadingIconBox>
        </FormFieldShell>

        {/* Phone Number (Sri Lankan format) */}
        <FormFieldShell
          id="reg-phone"
          label="Phone Number"
          required
          hint="Sri Lankan format: 077 123 4567 or +94 77 123 4567"
          error={errors.phone}
        >
          <LeadingIconBox icon={<Phone className="h-4 w-4" />}>
            <input
              id="reg-phone"
              name="phone"
              type="tel"
              autoComplete="tel"
              placeholder="077 123 4567"
              value={values.phone}
              onChange={(e) => onFieldChange('phone', e.target.value)}
              onBlur={() => onFieldBlur('phone')}
              aria-required="true"
              aria-invalid={Boolean(errors.phone)}
              aria-describedby={errors.phone ? 'reg-phone-error' : 'reg-phone-hint'}
              className={getFieldControlClasses(Boolean(errors.phone), true)}
            />
          </LeadingIconBox>
        </FormFieldShell>

        {/* Age or Date of Birth */}
        <div className="space-y-1.5">
          <div className="flex flex-wrap items-center justify-between gap-2">
            <label
              htmlFor={values.ageOrDobMode === 'dob' ? 'reg-dob' : 'reg-age'}
              className="block text-xs font-semibold tracking-[0.04em] text-[#171717]"
            >
              {values.ageOrDobMode === 'dob' ? 'Date of Birth' : 'Age'}
              <span aria-hidden="true" className="ml-1 text-[#C8102E]">
                *
              </span>
            </label>

            <div
              role="group"
              aria-label="Choose Date of Birth or Age input"
              className="inline-flex rounded-full border border-[#171717]/10 bg-[#FAF9F7] p-0.5 text-[11px] font-semibold"
            >
              <button
                type="button"
                onClick={() => handleModeSwitch('dob')}
                aria-pressed={values.ageOrDobMode === 'dob'}
                className={cn(
                  'rounded-full px-2.5 py-0.5 transition-all cursor-pointer',
                  values.ageOrDobMode === 'dob'
                    ? 'bg-[#171717] text-white shadow-xs'
                    : 'text-[#666666] hover:text-[#171717]',
                )}
              >
                DOB
              </button>
              <button
                type="button"
                onClick={() => handleModeSwitch('age')}
                aria-pressed={values.ageOrDobMode === 'age'}
                className={cn(
                  'rounded-full px-2.5 py-0.5 transition-all cursor-pointer',
                  values.ageOrDobMode === 'age'
                    ? 'bg-[#171717] text-white shadow-xs'
                    : 'text-[#666666] hover:text-[#171717]',
                )}
              >
                Age
              </button>
            </div>
          </div>

          {values.ageOrDobMode === 'dob' ? (
            <>
              <LeadingIconBox icon={<Calendar className="h-4 w-4" />}>
                <input
                  id="reg-dob"
                  name="dateOfBirth"
                  type="date"
                  max={new Date().toISOString().split('T')[0]}
                  min="1900-01-01"
                  value={values.dateOfBirth}
                  onChange={(e) => onFieldChange('dateOfBirth', e.target.value)}
                  onBlur={() => onFieldBlur('dateOfBirth')}
                  aria-required="true"
                  aria-invalid={Boolean(errors.dateOfBirth)}
                  aria-describedby={errors.dateOfBirth ? 'reg-dob-error' : 'reg-dob-hint'}
                  className={getFieldControlClasses(Boolean(errors.dateOfBirth), true)}
                />
              </LeadingIconBox>
              {errors.dateOfBirth ? (
                <p id="reg-dob-error" role="alert" className="text-xs font-medium text-[#C8102E]">
                  {errors.dateOfBirth}
                </p>
              ) : (
                <p id="reg-dob-hint" className="text-[11px] leading-relaxed text-[#666666]">
                  {PRIVACY_CONSENT_CONFIG.medicalDisclaimer}
                </p>
              )}
            </>
          ) : (
            <>
              <LeadingIconBox icon={<Calendar className="h-4 w-4" />}>
                <input
                  id="reg-age"
                  name="age"
                  type="number"
                  inputMode="numeric"
                  min={1}
                  max={120}
                  placeholder="e.g. 22"
                  value={values.age}
                  onChange={(e) => onFieldChange('age', e.target.value)}
                  onBlur={() => onFieldBlur('age')}
                  aria-required="true"
                  aria-invalid={Boolean(errors.age)}
                  aria-describedby={errors.age ? 'reg-age-error' : 'reg-age-hint'}
                  className={getFieldControlClasses(Boolean(errors.age), true)}
                />
              </LeadingIconBox>
              {errors.age ? (
                <p id="reg-age-error" role="alert" className="text-xs font-medium text-[#C8102E]">
                  {errors.age}
                </p>
              ) : (
                <p id="reg-age-hint" className="text-[11px] leading-relaxed text-[#666666]">
                  {PRIVACY_CONSENT_CONFIG.medicalDisclaimer}
                </p>
              )}
            </>
          )}
        </div>

        {/* Blood Group (Optional) */}
        <FormFieldShell
          id="reg-bloodGroup"
          label="Blood Group"
          optionalTag="Optional"
          hint="Select 'I Don't Know' or leave blank if unsure."
          error={errors.bloodGroup}
        >
          <RegistrationSelect
            id="reg-bloodGroup"
            name="bloodGroup"
            placeholder="Select blood group (optional)"
            options={BLOOD_GROUP_OPTIONS}
            leadingIcon={<Droplets className="h-4 w-4" />}
            value={values.bloodGroup}
            onChange={(e) => onFieldChange('bloodGroup', e.target.value)}
            onBlur={() => onFieldBlur('bloodGroup')}
            hasError={Boolean(errors.bloodGroup)}
            aria-invalid={Boolean(errors.bloodGroup)}
            aria-describedby={errors.bloodGroup ? 'reg-bloodGroup-error' : 'reg-bloodGroup-hint'}
          />
        </FormFieldShell>
      </div>
    </fieldset>
  );
}
