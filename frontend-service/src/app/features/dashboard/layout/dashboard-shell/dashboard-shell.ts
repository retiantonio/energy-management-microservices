import { Component, DestroyRef, effect, inject } from '@angular/core';
import { RouterOutlet } from '@angular/router';
import { AlertStack } from '../../../../core/components/alert-stack/alert-stack';
import { RealtimeService } from '../../../../core/realtime/realtime.service';
import { SessionStore } from '../../../../core/session/session.store';
import { DashboardSidebar } from '../dashboard-sidebar/dashboard-sidebar';

@Component({
  imports: [AlertStack, DashboardSidebar, RouterOutlet],
  selector: 'app-dashboard-shell',
  styleUrl: './dashboard-shell.scss',
  templateUrl: './dashboard-shell.html',
})
export class DashboardShell {
  private readonly realtime = inject(RealtimeService);
  private readonly session = inject(SessionStore).session;

  constructor() {
    // Live alerts and chat messages arrive over one WebSocket while the user is logged in.
    effect(() => {
      const token = this.session()?.token;
      if (token) {
        this.realtime.connect(token);
      } else {
        this.realtime.disconnect();
      }
    });
    inject(DestroyRef).onDestroy(() => this.realtime.disconnect());
  }
}
