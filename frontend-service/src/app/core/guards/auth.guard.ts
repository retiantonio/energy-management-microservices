import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';
import { UserRole } from '../../features/authentication/pages/login/models/login.models';
import { RoutePaths } from '../constants/route-paths';
import { SessionStore } from '../session/session.store';

export const authGuard: CanActivateFn = () => {
  const router = inject(Router);
  return inject(SessionStore).session() ? true : router.parseUrl(`/${RoutePaths.login}`);
};

export const guestGuard: CanActivateFn = () => {
  const router = inject(Router);
  return inject(SessionStore).session() ? router.parseUrl(`/${RoutePaths.dashboard}`) : true;
};

export const adminGuard: CanActivateFn = () => requireRole('ADMIN');
export const clientGuard: CanActivateFn = () => requireRole('CLIENT');

function requireRole(role: UserRole) {
  const router = inject(Router);
  const session = inject(SessionStore).session();

  if (!session) {
    return router.parseUrl(`/${RoutePaths.login}`);
  }

  return session.role === role ? true : router.parseUrl(`/${RoutePaths.dashboard}`);
}
