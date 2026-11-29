import { BookOpen, Building2, GraduationCap, IdCard } from 'lucide-react';
import {
  ACADEMIC_YEAR_OPTIONS,
  FACULTY_OPTIONS,
  SEMESTER_OPTIONS,
} from '@/data/registrationConfig';
import {
  FormFieldShell,
  LeadingIconBox,
  RegistrationSelect,
  getFieldControlClasses,
} from '@/features/registration/FormFieldPrimitives';
import type {
  DonorRegistrationErrors,
  DonorRegistrationField,
  DonorRegistrationFormValues,
} from '@/features/registration/registrationValidation';

interface StudentInformationFieldsProps {
  values: DonorRegistrationFormValues;
  errors: DonorRegistrationErrors;
  onFieldChange: <K extends DonorRegistrationField>(
    field: K,
    value: DonorRegistrationFormValues[K],
  ) => void;
  onFieldBlur: (field: DonorRegistrationField) => void;
}

/**
 * Step 08 Section 02: Modern Bento Student Information Card.
 */
export function StudentInformationFields({
  values,
  errors,
  onFieldChange,
  onFieldBlur,
}: StudentInformationFieldsProps) {
  return (
    <fieldset className="reg-form-section rounded-3xl border border-[#171717]/8 bg-white p-5 shadow-[0_14px_40px_-24px_rgba(23,23,23,0.12)] sm:p-7">
      <div className="mb-5 flex flex-wrap items-center justify-between gap-3 border-b border-[#171717]/8 pb-4">
        <div className="flex items-center gap-2.5">
          <span className="inline-flex h-7 w-7 items-center justify-center rounded-lg bg-[#C8102E]/10 font-display text-xs font-bold text-[#C8102E]">
            02
          </span>
          <legend className="font-display text-sm font-bold tracking-[0.06em] text-[#171717] uppercase">
            Student Information
          </legend>
        </div>

        <label className="inline-flex cursor-pointer items-center gap-2 rounded-full border border-[#171717]/10 bg-[#FAF9F7] px-3 py-1 text-xs font-semibold text-[#171717] transition-colors hover:border-[#C8102E]/30">
          <input
            type="checkbox"
            checked={values.isStudentRegistrant}
            onChange={(e) => onFieldChange('isStudentRegistrant', e.target.checked)}
            className="h-3.5 w-3.5 rounded border-[#171717]/30 text-[#C8102E] accent-[#C8102E]"
          />
          <span>SLIIT Student</span>
        </label>
      </div>

      <div className="grid grid-cols-1 gap-5 sm:grid-cols-2">
        {/* IT Number / Student ID */}
        <FormFieldShell
          id="reg-studentId"
          label="IT Number / Student ID"
          required={values.isStudentRegistrant}
          optionalTag={values.isStudentRegistrant ? undefined : 'Optional'}
          hint={
            values.isStudentRegistrant
              ? 'e.g. IT23123456, BM23123456, EN23123456'
              : 'Optional if registering as staff or external guest'
          }
          error={errors.studentId}
        >
          <LeadingIconBox icon={<IdCard className="h-4 w-4" />}>
            <input
              id="reg-studentId"
              name="studentId"
              type="text"
              placeholder={values.isStudentRegistrant ? 'IT23XXXXXX' : 'Optional'}
              value={values.studentId}
              onChange={(e) => onFieldChange('studentId', e.target.value)}
              onBlur={() => onFieldBlur('studentId')}
              aria-required={values.isStudentRegistrant}
              aria-invalid={Boolean(errors.studentId)}
              aria-describedby={errors.studentId ? 'reg-studentId-error' : 'reg-studentId-hint'}
              className={getFieldControlClasses(Boolean(errors.studentId), true)}
            />
          </LeadingIconBox>
        </FormFieldShell>

        {/* Faculty Dropdown */}
        <FormFieldShell
          id="reg-faculty"
          label="Faculty"
          required={values.isStudentRegistrant}
          optionalTag={values.isStudentRegistrant ? undefined : 'Optional'}
          error={errors.faculty}
        >
          <RegistrationSelect
            id="reg-faculty"
            name="faculty"
            placeholder="Select faculty"
            options={FACULTY_OPTIONS}
            leadingIcon={<Building2 className="h-4 w-4" />}
            value={values.faculty}
            onChange={(e) => onFieldChange('faculty', e.target.value)}
            onBlur={() => onFieldBlur('faculty')}
            required={values.isStudentRegistrant}
            aria-required={values.isStudentRegistrant}
            hasError={Boolean(errors.faculty)}
            aria-invalid={Boolean(errors.faculty)}
            aria-describedby={errors.faculty ? 'reg-faculty-error' : undefined}
          />
        </FormFieldShell>

        {/* Academic Year Dropdown */}
        <FormFieldShell
          id="reg-academicYear"
          label="Academic Year"
          required={values.isStudentRegistrant}
          optionalTag={values.isStudentRegistrant ? undefined : 'Optional'}
          error={errors.academicYear}
        >
          <RegistrationSelect
            id="reg-academicYear"
            name="academicYear"
            placeholder="Select academic year"
            options={ACADEMIC_YEAR_OPTIONS}
            leadingIcon={<GraduationCap className="h-4 w-4" />}
            value={values.academicYear}
            onChange={(e) => onFieldChange('academicYear', e.target.value)}
            onBlur={() => onFieldBlur('academicYear')}
            required={values.isStudentRegistrant}
            aria-required={values.isStudentRegistrant}
            hasError={Boolean(errors.academicYear)}
            aria-invalid={Boolean(errors.academicYear)}
            aria-describedby={errors.academicYear ? 'reg-academicYear-error' : undefined}
          />
        </FormFieldShell>

        {/* Semester Dropdown */}
        <FormFieldShell
          id="reg-semester"
          label="Semester"
          required={values.isStudentRegistrant}
          optionalTag={values.isStudentRegistrant ? undefined : 'Optional'}
          error={errors.semester}
        >
          <RegistrationSelect
            id="reg-semester"
            name="semester"
            placeholder="Select semester"
            options={SEMESTER_OPTIONS}
            leadingIcon={<BookOpen className="h-4 w-4" />}
            value={values.semester}
            onChange={(e) => onFieldChange('semester', e.target.value)}
            onBlur={() => onFieldBlur('semester')}
            required={values.isStudentRegistrant}
            aria-required={values.isStudentRegistrant}
            hasError={Boolean(errors.semester)}
            aria-invalid={Boolean(errors.semester)}
            aria-describedby={errors.semester ? 'reg-semester-error' : undefined}
          />
        </FormFieldShell>
      </div>
    </fieldset>
  );
}
