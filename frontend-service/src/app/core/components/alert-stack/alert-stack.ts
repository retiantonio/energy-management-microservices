import { DatePipe, DecimalPipe } from '@angular/common';
import { Component, inject } from '@angular/core';
import { RealtimeService } from '../../realtime/realtime.service';

@Component({
  imports: [DatePipe, DecimalPipe],
  selector: 'app-alert-stack',
  styleUrl: './alert-stack.scss',
  templateUrl: './alert-stack.html',
})
export class AlertStack {
  protected readonly realtime = inject(RealtimeService);
}
