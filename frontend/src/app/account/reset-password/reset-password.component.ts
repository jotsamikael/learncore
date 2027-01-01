import { Component } from '@angular/core';
import { FormControl, FormGroup, FormsModule, ReactiveFormsModule, Validators } from '@angular/forms';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { finalize } from 'rxjs';

import { LearncoreApiService } from '../../core/services/learncore-api.service';
import { getApiErrorMessage } from '../../core/utils/api-error.utils';

/**
 * Forgotten password, in two steps: ask for the code, then enter it with the new password.
 * The link in the email opens the second step, and names the tenant of the account.
 */
@Component({
  selector: 'app-reset-password',
  standalone: true,
  imports: [FormsModule, ReactiveFormsModule, RouterLink],
  templateUrl: './reset-password.component.html',
})
export class ResetPasswordComponent {
  step: 'request' | 'reset' | 'done';
  submitted = false;
  loading = false;
  error = '';
  readonly tenant?: string;

  readonly email = new FormControl('', {
    nonNullable: true,
    validators: [Validators.required, Validators.email],
  });
  readonly resetForm = new FormGroup({
    code: new FormControl('', {
      nonNullable: true,
      validators: [Validators.required, Validators.pattern(/^\s*\d{6}\s*$/)],
    }),
    newPassword: new FormControl('', {
      nonNullable: true,
      validators: [Validators.required, Validators.minLength(8)],
    }),
    confirmation: new FormControl('', { nonNullable: true }),
  });

  constructor(
    route: ActivatedRoute,
    private readonly api: LearncoreApiService
  ) {
    this.step = route.snapshot.data['step'];
    this.tenant = route.snapshot.queryParamMap.get('tenant') ?? undefined;
  }

  get passwordsDiffer(): boolean {
    const { newPassword, confirmation } = this.resetForm.getRawValue();
    return newPassword !== confirmation;
  }

  showStep(step: 'request' | 'reset'): void {
    this.step = step;
    this.submitted = false;
    this.error = '';
  }

  requestCode(): void {
    this.submitted = true;
    this.error = '';
    if (this.email.invalid) {
      return;
    }
    this.loading = true;
    this.api
      .forgotPassword(this.email.value.trim(), this.tenant)
      .pipe(finalize(() => (this.loading = false)))
      .subscribe({
        next: () => this.showStep('reset'),
        error: (err) => (this.error = getApiErrorMessage(err, 'Failed to send the code.')),
      });
  }

  resetPassword(): void {
    this.submitted = true;
    this.error = '';
    if (this.email.invalid || this.resetForm.invalid || this.passwordsDiffer) {
      return;
    }
    const { code, newPassword } = this.resetForm.getRawValue();
    this.loading = true;
    this.api
      .resetPassword({ email: this.email.value.trim(), token: code.trim(), newPassword }, this.tenant)
      .pipe(finalize(() => (this.loading = false)))
      .subscribe({
        next: () => (this.step = 'done'),
        error: (err) => (this.error = getApiErrorMessage(err, 'Failed to change the password.')),
      });
  }
}
