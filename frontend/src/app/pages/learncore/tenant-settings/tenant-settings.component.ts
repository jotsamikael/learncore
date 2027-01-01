import { Component, OnDestroy, OnInit } from '@angular/core';
import { FormControl, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { finalize } from 'rxjs';

import { PermissionCodes } from '../../../core/constants/permission-codes';
import { chatMessagesData } from '../../../core/data/advancedForm';
import { CountryOption } from '../../../core/models/country-option';
import { PermissionService } from '../../../core/services/permission.service';
import { TenantsApiService } from '../../../core/services/tenants-api.service';
import { getApiErrorMessage } from '../../../core/utils/api-error.utils';
import { TenantResponse } from '../../../learncoreservices/models/tenant-response';
import { SharedModule } from '../../../shared/shared.module';

const MAX_LOGO_BYTES = 5 * 1024 * 1024;

/** The academy's own profile, for its administrators. */
@Component({
  selector: 'app-tenant-settings',
  standalone: true,
  imports: [ReactiveFormsModule, SharedModule],
  templateUrl: './tenant-settings.component.html',
})
export class TenantSettingsComponent implements OnInit, OnDestroy {
  readonly breadCrumbItems = [{ label: 'Learncore' }, { label: 'Tenant settings', active: true }];
  readonly countryNames = (chatMessagesData as CountryOption[]).map((c) => c.countryName);

  tenant: TenantResponse | null = null;
  loading = false;
  loadError = '';
  submitted = false;
  saving = false;
  saveError = '';
  saveSuccess = false;

  logoFile: File | null = null;
  logoPreview: string | null = null;
  logoError = '';

  readonly form = new FormGroup({
    name: new FormControl('', {
      nonNullable: true,
      validators: [Validators.required, Validators.pattern(/\S/), Validators.maxLength(150)],
    }),
    examFocus: new FormControl('', { nonNullable: true, validators: [Validators.maxLength(50)] }),
    email: new FormControl('', {
      nonNullable: true,
      validators: [Validators.email, Validators.maxLength(150)],
    }),
    phone: new FormControl('', { nonNullable: true, validators: [Validators.maxLength(30)] }),
    country: new FormControl('', { nonNullable: true, validators: [Validators.maxLength(32)] }),
    description: new FormControl('', { nonNullable: true, validators: [Validators.maxLength(500)] }),
  });

  constructor(
    private readonly tenantsApi: TenantsApiService,
    private readonly permissionService: PermissionService
  ) {}

  ngOnInit(): void {
    this.loadTenant();
  }

  ngOnDestroy(): void {
    this.clearLogo();
  }

  get canUpdate(): boolean {
    return this.permissionService.can(PermissionCodes.ADMIN_TENANT_UPDATE);
  }

  /** The saved country stays selectable even when it is not in the list. */
  get countryChoices(): string[] {
    const saved = this.tenant?.country;
    return !saved || this.countryNames.includes(saved) ? this.countryNames : [saved, ...this.countryNames];
  }

  loadTenant(): void {
    this.loading = true;
    this.loadError = '';
    this.tenantsApi
      .getOwnTenant()
      .pipe(finalize(() => (this.loading = false)))
      .subscribe({
        next: (tenant) => this.showTenant(tenant),
        error: (err) => {
          this.loadError = getApiErrorMessage(err, 'Failed to load the settings.');
        },
      });
  }

  onLogoSelected(input: HTMLInputElement): void {
    const file = input.files?.[0];
    input.value = '';
    if (!file) {
      return;
    }
    this.clearLogo();
    if (!['image/jpeg', 'image/png', 'image/webp'].includes(file.type)) {
      this.logoError = 'Choose a JPEG, PNG or WebP image.';
    } else if (file.size > MAX_LOGO_BYTES) {
      this.logoError = 'The logo must be 5 MB or smaller.';
    } else {
      this.logoFile = file;
      this.logoPreview = URL.createObjectURL(file);
    }
  }

  submit(): void {
    this.submitted = true;
    this.saveError = '';
    this.saveSuccess = false;
    if (this.form.invalid) {
      return;
    }
    this.saving = true;
    this.tenantsApi
      // Without its current address, the API would remove the logo
      .updateOwnTenant({ ...this.form.getRawValue(), logoUrl: this.tenant?.logoUrl }, this.logoFile)
      .pipe(finalize(() => (this.saving = false)))
      .subscribe({
        next: (tenant) => {
          this.clearLogo();
          this.showTenant(tenant);
          this.submitted = false;
          this.saveSuccess = true;
        },
        error: (err) => {
          this.saveError = getApiErrorMessage(err, 'Failed to save the settings.');
        },
      });
  }

  private showTenant(tenant: TenantResponse): void {
    this.tenant = tenant;
    this.form.reset({
      name: tenant.name ?? '',
      examFocus: tenant.examFocus ?? '',
      email: tenant.email ?? '',
      phone: tenant.phone ?? '',
      country: tenant.country ?? '',
      description: tenant.description ?? '',
    });
    if (!this.canUpdate) {
      this.form.disable();
    }
  }

  private clearLogo(): void {
    if (this.logoPreview) {
      URL.revokeObjectURL(this.logoPreview);
    }
    this.logoFile = null;
    this.logoPreview = null;
    this.logoError = '';
  }
}
