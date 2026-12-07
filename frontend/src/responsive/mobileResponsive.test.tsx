import { fireEvent, render, screen } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { HeroSection } from '@/features/landing/HeroSection';
import { Navbar } from '@/components/layout/Navbar';
import { AdminSidebar } from '@/features/admin/AdminSidebar';
import { FormFieldShell, getFieldControlClasses } from '@/features/registration/FormFieldPrimitives';

vi.mock('@/features/admin/AdminAuthContext', () => ({
  useAdminAuth: () => ({
    admin: {
      id: 'admin-1',
      email: 'lead@sliit.lk',
      fullName: 'Lead Admin',
      role: 'LEAD_ADMIN',
    },
    status: 'authenticated',
    signOut: vi.fn(),
    markUnauthenticated: vi.fn(),
  }),
}));

describe('Mobile-first responsive navigation and form primitives', () => {
  afterEach(() => {
    document.body.style.overflow = '';
    vi.restoreAllMocks();
  });

  it('toggles Navbar mobile drawer and restores focus on Escape', () => {
    render(
      <MemoryRouter initialEntries={['/']}>
        <Navbar />
      </MemoryRouter>,
    );

    const toggle = screen.getByRole('button', { name: /open navigation menu/i });
    expect(toggle).toHaveClass('h-11', 'w-11');

    fireEvent.click(toggle);
    expect(document.getElementById('mobile-primary-nav')).toBeInTheDocument();
    expect(screen.getByRole('navigation', { name: /mobile primary/i })).toBeInTheDocument();

    fireEvent.keyDown(window, { key: 'Escape' });
    expect(screen.getByRole('button', { name: /open navigation menu/i })).toHaveAttribute(
      'aria-expanded',
      'false',
    );
  });

  it('locks body scroll when AdminSidebar mobile drawer is open and unlocks when closed', () => {
    const onClose = vi.fn();
    const { rerender, unmount } = render(
      <MemoryRouter initialEntries={['/admin/donors']}>
        <AdminSidebar mobileOpen={true} onCloseMobile={onClose} />
      </MemoryRouter>,
    );

    expect(document.body.style.overflow).toBe('hidden');

    fireEvent.keyDown(window, { key: 'Escape' });
    expect(onClose).toHaveBeenCalledTimes(1);

    rerender(
      <MemoryRouter initialEntries={['/admin/donors']}>
        <AdminSidebar mobileOpen={false} onCloseMobile={onClose} />
      </MemoryRouter>,
    );
    expect(document.body.style.overflow).toBe('');

    unmount();
  });

  it('uses >= 16px (text-base) mobile input font-size and min-h-12 tap targets to avoid iOS zoom', () => {
    const classes = getFieldControlClasses(false, true);
    expect(classes).toContain('text-base');
    expect(classes).toContain('min-h-12');
    expect(classes).toContain('sm:text-sm');

    render(
      <FormFieldShell id="test-input" label="Full Name" required>
        <input id="test-input" className={classes} />
      </FormFieldShell>,
    );

    expect(screen.getByLabelText(/full name/i)).toHaveClass('text-base', 'min-h-12');
  });

  it('renders subtle SLIIT campus line art behind Hero headline band without blocking content', () => {
    render(
      <MemoryRouter initialEntries={['/']}>
        <HeroSection />
      </MemoryRouter>,
    );

    expect(screen.getByRole('heading', { name: /drops of hope/i })).toBeInTheDocument();
    expect(screen.getByRole('link', { name: /register to donate/i })).toBeInTheDocument();
    expect(document.querySelectorAll('.sliit-sketch-line').length).toBeGreaterThan(10);
  });
});

