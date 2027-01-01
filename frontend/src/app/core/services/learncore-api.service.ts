import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { map } from 'rxjs/operators';
import { ApiConfiguration } from '../../learncoreservices/api-configuration';
import { changePassword } from '../../learncoreservices/fn/authentication/change-password';
import { forgotPassword } from '../../learncoreservices/fn/authentication/forgot-password';
import { logout } from '../../learncoreservices/fn/authentication/logout';
import { refresh } from '../../learncoreservices/fn/authentication/refresh';
import { resetPassword } from '../../learncoreservices/fn/authentication/reset-password';
import { staffLogin } from '../../learncoreservices/fn/authentication/staff-login';
import { superAdminLogin } from '../../learncoreservices/fn/authentication/super-admin-login';
import { getOwnTenant } from '../../learncoreservices/fn/tenant-admin-settings/get-own-tenant';
import { viewPermissions } from '../../learncoreservices/fn/user-profile/view-permissions';
import { AuthenticationResponse } from '../../learncoreservices/models/authentication-response';
import { ChangePasswordRequest } from '../../learncoreservices/models/change-password-request';
import { PermissionResponse } from '../../learncoreservices/models/permission-response';
import { ResetPasswordRequest } from '../../learncoreservices/models/reset-password-request';
import { TenantResponse } from '../../learncoreservices/models/tenant-response';

export interface StaffLoginParams {
  email: string;
  password: string;
  /** Needed only when the same credentials open accounts in several tenants. */
  tenant?: string;
}

@Injectable({ providedIn: 'root' })
export class LearncoreApiService {

  constructor(
    private readonly http: HttpClient,
    private readonly apiConfig: ApiConfiguration
  ) {}

  staffLogin(params: StaffLoginParams): Observable<AuthenticationResponse> {
    return staffLogin(this.http, this.apiConfig.rootUrl, {
      tenant: params.tenant,
      body: {
        email: params.email,
        password: params.password,
      },
    }).pipe(map(response => response.body));
  }

  superAdminLogin(params: StaffLoginParams): Observable<AuthenticationResponse> {
    return superAdminLogin(this.http, this.apiConfig.rootUrl, {
      body: {
        email: params.email,
        password: params.password,
      },
    }).pipe(map(response => response.body));
  }

  refreshAccessToken(refreshToken: string): Observable<AuthenticationResponse> {
    return refresh(this.http, this.apiConfig.rootUrl, {
      body: { refreshToken },
    }).pipe(map(response => response.body));
  }

  logout(refreshToken: string): Observable<void> {
    return logout(this.http, this.apiConfig.rootUrl, {
      body: { refreshToken },
    }).pipe(map(() => undefined));
  }

  /** Ends every session of the user: the refresh token no longer works afterwards. */
  changePassword(body: ChangePasswordRequest): Observable<void> {
    return changePassword(this.http, this.apiConfig.rootUrl, { body }).pipe(map(() => undefined));
  }

  /** Emails a code. The answer is the same when no account uses this address. */
  forgotPassword(email: string, tenant?: string): Observable<void> {
    return forgotPassword(this.http, this.apiConfig.rootUrl, { tenant, body: { email } }).pipe(
      map(() => undefined)
    );
  }

  resetPassword(body: ResetPasswordRequest, tenant?: string): Observable<void> {
    return resetPassword(this.http, this.apiConfig.rootUrl, { tenant, body }).pipe(
      map(() => undefined)
    );
  }

  getMyPermissions(): Observable<PermissionResponse[]> {
    return viewPermissions(this.http, this.apiConfig.rootUrl).pipe(
      map(response => response.body)
    );
  }

  getOwnTenant(): Observable<TenantResponse> {
    return getOwnTenant(this.http, this.apiConfig.rootUrl).pipe(
      map(response => response.body)
    );
  }
}
