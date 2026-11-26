import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { ApiEndpoints } from '../../../core/constants/api-endpoints';
import { DailyConsumption } from '../models/consumption.models';

@Injectable({ providedIn: 'root' })
export class MonitoringService {
  private readonly http = inject(HttpClient);

  getDailyConsumption(deviceId: string, date: string, zone: string): Observable<DailyConsumption> {
    return this.http.get<DailyConsumption>(
      `${ApiEndpoints.monitoring}/devices/${encodeURIComponent(deviceId)}/consumption`,
      { params: { date, zone } },
    );
  }
}
