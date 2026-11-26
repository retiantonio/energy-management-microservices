import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { Device } from '../../devices/models/device.models';
import { DailyConsumption } from '../models/consumption.models';
import { ConsumptionHistoryPage } from './consumption-history';

describe('ConsumptionHistoryPage', () => {
  const devices: Device[] = [
    {
      id: 'lamp',
      name: 'Desk lamp',
      description: null,
      maxEnergyConsumption: 1,
      ownerUserId: 'user',
    },
    { id: 'fan', name: 'Fan', description: null, maxEnergyConsumption: 2, ownerUserId: 'user' },
  ];
  const day = '2026-04-15';
  let httpTesting: HttpTestingController;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [ConsumptionHistoryPage],
      providers: [provideHttpClient(), provideHttpClientTesting()],
    }).compileComponents();
    httpTesting = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    httpTesting.verify();
  });

  function expectHistory(deviceId: string, date?: string) {
    return httpTesting.expectOne(
      (request) =>
        request.url === `/api/monitoring/devices/${deviceId}/consumption` &&
        (!date || request.params.get('date') === date),
    );
  }

  function historyFor(deviceId: string, date: string): DailyConsumption {
    return {
      deviceId,
      date,
      zone: 'Europe/Bucharest',
      hours: Array.from({ length: 24 }, (_, hour) => ({
        hour,
        consumptionKwh: hour === 12 ? 1.5 : 0,
      })),
    };
  }

  it('loads a calendar day and displays all 24 hours in the chart and values table', async () => {
    const fixture = TestBed.createComponent(ConsumptionHistoryPage);
    fixture.detectChanges();
    httpTesting.expectOne('/api/devices').flush(devices);
    const initial = expectHistory('lamp');
    expect(initial.request.params.get('zone')).toBeTruthy();
    initial.flush(historyFor('lamp', initial.request.params.get('date')!));
    fixture.detectChanges();
    await fixture.whenStable();

    const page = fixture.nativeElement as HTMLElement;
    const date = page.querySelector<HTMLInputElement>('#consumption-date')!;
    date.value = day;
    date.dispatchEvent(new Event('input'));
    expectHistory('lamp', day).flush(historyFor('lamp', day));
    fixture.detectChanges();

    expect(page.querySelectorAll('.chart-series li')).toHaveLength(24);
    expect(page.querySelectorAll('tbody tr')).toHaveLength(24);
    expect(page.querySelector('tbody tr:last-child th')?.textContent).toContain('23:00');
    expect(page.querySelector('tbody tr:nth-child(13) td')?.textContent).toContain('1.5');
    expect(page.querySelector('.total')?.textContent).toContain('1.5 kWh');
  });

  it('cancels stale device requests and can retry the latest selection after an error', async () => {
    const fixture = TestBed.createComponent(ConsumptionHistoryPage);
    fixture.detectChanges();
    httpTesting.expectOne('/api/devices').flush(devices);
    const firstDeviceRequest = expectHistory('lamp');
    fixture.detectChanges();
    await fixture.whenStable();

    const page = fixture.nativeElement as HTMLElement;
    const device = page.querySelector<HTMLSelectElement>('#consumption-device')!;
    device.value = 'fan';
    device.dispatchEvent(new Event('change'));
    expect(firstDeviceRequest.cancelled).toBe(true);

    expectHistory('fan').flush(
      { message: 'Monitoring unavailable' },
      { status: 503, statusText: 'Unavailable' },
    );
    fixture.detectChanges();
    expect(page.querySelector('app-http-error-notice')?.textContent).toContain(
      'Monitoring unavailable',
    );

    page.querySelector<HTMLButtonElement>('.retry')!.click();
    const retry = expectHistory('fan');
    retry.flush(historyFor('fan', retry.request.params.get('date')!));
    fixture.detectChanges();

    expect(page.querySelector('app-http-error-notice')).toBeNull();
    expect(page.querySelectorAll('.chart-series li')).toHaveLength(24);
  });
});
