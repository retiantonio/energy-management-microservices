export interface HourlyConsumption {
  hour: number;
  consumptionKwh: number;
}

export interface DailyConsumption {
  deviceId: string;
  date: string;
  zone: string;
  hours: HourlyConsumption[];
}
