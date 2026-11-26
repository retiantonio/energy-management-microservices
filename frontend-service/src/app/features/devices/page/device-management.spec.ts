import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { AuthResponse } from '../../authentication/pages/login/models/login.models';
import { AuthService } from '../../authentication/pages/login/services/auth.service';
import { DeviceManagementPage } from './device-management';

describe('DeviceManagementPage', () => {
  let authService: AuthService;
  let httpTesting: HttpTestingController;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [DeviceManagementPage],
      providers: [provideHttpClient(), provideHttpClientTesting()],
    }).compileComponents();
    authService = TestBed.inject(AuthService);
    httpTesting = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    httpTesting.verify();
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

  it('should show owned device cards and no admin actions to a client', () => {
    setSession('CLIENT');
    const fixture = TestBed.createComponent(DeviceManagementPage);
    fixture.detectChanges();

    httpTesting.expectNone('/api/users');
    httpTesting.expectOne('/api/devices').flush([
      {
        id: 'device-1',
        name: 'Desk lamp',
        description: 'Office light',
        maxEnergyConsumption: 4.5,
        ownerUserId: '00000000-0000-0000-0000-000000000001',
      },
    ]);
    fixture.detectChanges();

    const page = fixture.nativeElement as HTMLElement;
    expect(page.querySelector('h1')?.textContent).toContain('My devices');
    expect(page.querySelector('.device-card h2')?.textContent).toContain('Desk lamp');
    expect(page.querySelector('.device-id')).toBeNull();
    expect(page.querySelector('.card-actions')).toBeNull();
    expect(page.querySelector('.toolbar > button')).toBeNull();
  });

  it('should load users and expose device actions to an admin', () => {
    setSession('ADMIN');
    const fixture = TestBed.createComponent(DeviceManagementPage);
    fixture.detectChanges();

    const deviceId = '00000000-0000-0000-0000-000000000002';
    httpTesting.expectOne('/api/devices').flush([
      {
        id: deviceId,
        name: 'Desk lamp',
        description: null,
        maxEnergyConsumption: 4.5,
        ownerUserId: null,
      },
    ]);
    httpTesting.expectOne('/api/users').flush([
      {
        uuid: 'user-1',
        name: 'Jane Doe',
        email: 'jane@example.com',
        address: '1 Main Street',
        role: 'CLIENT',
      },
    ]);
    fixture.detectChanges();

    const page = fixture.nativeElement as HTMLElement;
    expect(page.querySelector('h1')?.textContent).toContain('Device management');
    expect(page.querySelector('.device-id')?.textContent).toBe(deviceId);

    const createButton = page.querySelector('.toolbar > button') as HTMLButtonElement;
    expect(createButton).not.toBeNull();
    const dialog = page.querySelector('dialog') as HTMLDialogElement;
    if (typeof dialog.showModal !== 'function') {
      dialog.showModal = () => {
        dialog.open = true;
      };
    }
    createButton.click();
    fixture.detectChanges();
    expect(dialog.open).toBe(true);
    expect(page.querySelector('select[name="createOwner"]')).not.toBeNull();
  });
});
