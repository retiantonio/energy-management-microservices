import { DecimalPipe } from '@angular/common';
import { Component, DestroyRef, OnInit, computed, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormsModule } from '@angular/forms';
import { EMPTY, Subject, catchError, switchMap } from 'rxjs';
import { HttpErrorNotice } from '../../../core/components/http-error-notice/http-error-notice';
import { HttpErrorDetails, getHttpErrorDetails } from '../../../core/utils/http-error-message';
import { Device } from '../../devices/models/device.models';
import { DeviceService } from '../../devices/services/device.service';
import { DailyConsumption } from '../models/consumption.models';
import { MonitoringService } from '../services/monitoring.service';

const SCALE_INTERVALS = 4;

function today(): string {
  const now = new Date();
  const month = String(now.getMonth() + 1).padStart(2, '0');
  const day = String(now.getDate()).padStart(2, '0');
  return `${now.getFullYear()}-${month}-${day}`;
}

@Component({
  imports: [DecimalPipe, FormsModule, HttpErrorNotice],
  selector: 'app-consumption-history-page',
  styleUrl: './consumption-history.scss',
  templateUrl: './consumption-history.html',
})
export class ConsumptionHistoryPage implements OnInit {
  private readonly deviceService = inject(DeviceService);
  private readonly monitoringService = inject(MonitoringService);
  private readonly destroyRef = inject(DestroyRef);
  private readonly historyRequests = new Subject<{ deviceId: string; date: string } | null>();
  private readonly zone = Intl.DateTimeFormat().resolvedOptions().timeZone || 'UTC';

  protected readonly devices = signal<Device[]>([]);
  protected readonly deviceId = signal('');
  protected readonly date = signal(today());
  protected readonly history = signal<DailyConsumption | null>(null);
  protected readonly isLoadingDevices = signal(true);
  protected readonly isLoadingHistory = signal(false);
  protected readonly devicesError = signal<HttpErrorDetails | null>(null);
  protected readonly historyError = signal<HttpErrorDetails | null>(null);
  protected readonly total = computed(
    () => this.history()?.hours.reduce((sum, { consumptionKwh }) => sum + consumptionKwh, 0) ?? 0,
  );
  protected readonly scaleMax = computed(() => {
    const peak = Math.max(0, ...(this.history()?.hours.map((hour) => hour.consumptionKwh) ?? []));
    if (peak === 0) {
      return 1;
    }

    const interval = peak / SCALE_INTERVALS;
    const magnitude = 10 ** Math.floor(Math.log10(interval));
    return Math.ceil(interval / magnitude) * magnitude * SCALE_INTERVALS;
  });
  protected readonly scaleTicks = computed(() =>
    Array.from(
      { length: SCALE_INTERVALS + 1 },
      (_, index) => (this.scaleMax() * (SCALE_INTERVALS - index)) / SCALE_INTERVALS,
    ),
  );

  ngOnInit(): void {
    this.historyRequests
      .pipe(
        switchMap((request) => {
          if (!request) {
            return EMPTY;
          }

          return this.monitoringService
            .getDailyConsumption(request.deviceId, request.date, this.zone)
            .pipe(
              catchError((error: unknown) => {
                this.historyError.set(
                  getHttpErrorDetails(error, 'Could not load hourly consumption.'),
                );
                this.isLoadingHistory.set(false);
                return EMPTY;
              }),
            );
        }),
        takeUntilDestroyed(this.destroyRef),
      )
      .subscribe((history) => {
        this.history.set(history);
        this.isLoadingHistory.set(false);
      });

    this.loadDevices();
  }

  protected loadDevices(): void {
    this.isLoadingDevices.set(true);
    this.devicesError.set(null);
    this.deviceService
      .list()
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (devices) => {
          this.devices.set(devices);
          this.isLoadingDevices.set(false);
          this.selectDevice(devices[0]?.id ?? '');
        },
        error: (error: unknown) => {
          this.devicesError.set(getHttpErrorDetails(error, 'Could not load your devices.'));
          this.isLoadingDevices.set(false);
        },
      });
  }

  protected selectDevice(deviceId: string): void {
    this.deviceId.set(deviceId);
    this.loadHistory();
  }

  protected selectDate(date: string): void {
    this.date.set(date);
    this.loadHistory();
  }

  protected loadHistory(): void {
    const deviceId = this.deviceId();
    const date = this.date();
    const request = deviceId && date ? { deviceId, date } : null;

    this.history.set(null);
    this.historyError.set(null);
    this.isLoadingHistory.set(request !== null);
    this.historyRequests.next(request);
  }
}
