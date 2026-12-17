import { provideHttpClient } from '@angular/common/http';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { RealtimeService } from '../../../../core/realtime/realtime.service';
import { AuthResponse } from '../../../authentication/pages/login/models/login.models';
import { AuthService } from '../../../authentication/pages/login/services/auth.service';
import { DashboardShell } from './dashboard-shell';

describe('DashboardShell', () => {
  let authService: AuthService;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [DashboardShell],
      providers: [
        provideHttpClient(),
        provideRouter([]),
        {
          provide: RealtimeService,
          useValue: { connect: () => undefined, disconnect: () => undefined, alerts: () => [] },
        },
      ],
    }).compileComponents();
    authService = TestBed.inject(AuthService);
  });

  function setSession(role: AuthResponse['role']): void {
    authService.authResponse.set({
      token: 'test-token',
      username: 'johndoe',
      userId: '00000000-0000-0000-0000-000000000001',
      role,
      expiresInSeconds: 3600,
    });
  }

  it('should show Devices and hide Users for a client', () => {
    setSession('CLIENT');
    const fixture = TestBed.createComponent(DashboardShell);
    fixture.detectChanges();
    const page = fixture.nativeElement as HTMLElement;

    expect(page.querySelector('a[href="/dashboard/devices"]')).not.toBeNull();
    expect(page.querySelector('a[href="/dashboard/consumption"]')).not.toBeNull();
    expect(page.querySelector('a[href="/dashboard/users"]')).toBeNull();
    expect(page.querySelector('a[href="/dashboard/support"]')).not.toBeNull();
  });

  it('should show Users for an admin', () => {
    setSession('ADMIN');
    const fixture = TestBed.createComponent(DashboardShell);
    fixture.detectChanges();
    const page = fixture.nativeElement as HTMLElement;

    expect(page.querySelector('a[href="/dashboard/users"]')).not.toBeNull();
    expect(page.querySelector('a[href="/dashboard/consumption"]')).toBeNull();
  });
});
