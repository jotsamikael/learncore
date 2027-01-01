import { formatDate } from '@angular/common';
import { Component, OnInit, TemplateRef } from '@angular/core';
import { FormControl, FormsModule, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatPaginatorModule, PageEvent } from '@angular/material/paginator';
import { ActivatedRoute } from '@angular/router';
import { NgbModal, NgbModalRef } from '@ng-bootstrap/ng-bootstrap';
import { finalize } from 'rxjs';

import { PermissionCodes } from '../../../core/constants/permission-codes';
import { CommonService } from '../../../core/services/common.service';
import { PermissionService } from '../../../core/services/permission.service';
import { Quiz, QuizKind, QuizzesApiService } from '../../../core/services/quizzes-api.service';
import { getApiErrorMessage } from '../../../core/utils/api-error.utils';
import { SharedModule } from '../../../shared/shared.module';
import { QuizQuestionsPanelComponent } from './quiz-questions-panel.component';

type QuizStatus = 'past' | 'current' | 'upcoming';

const ISO_DATE = 'yyyy-MM-dd';

const LABELS = {
  daily: {
    title: 'Daily quizzes',
    name: 'daily quiz',
    dateLabel: 'Date',
    description: 'One quiz per day. Students can take it on that day only.',
    dateHint: 'Students can take the quiz on this day only.',
    current: 'Today',
  },
  weekly: {
    title: 'Weekly exams',
    name: 'weekly exam',
    dateLabel: 'First day',
    description: 'One exam per week. It stays open for 7 days.',
    dateHint: 'The exam stays open for 7 days from this date, usually a Monday.',
    current: 'Open',
  },
} as const;

/** Daily quizzes or weekly exams: the route data `kind` says which. */
@Component({
  selector: 'app-quizzes',
  standalone: true,
  imports: [
    FormsModule,
    ReactiveFormsModule,
    SharedModule,
    MatPaginatorModule,
    QuizQuestionsPanelComponent,
  ],
  templateUrl: './quizzes.component.html',
})
export class QuizzesComponent implements OnInit {
  readonly kind: QuizKind;
  readonly labels: (typeof LABELS)[QuizKind];
  breadCrumbItems: Array<{ label?: string; active?: boolean }> = [];

  quizzes: Quiz[] = [];
  total = 0;
  pageIndex = 0;
  pageSize = 10;
  dateFilter = '';
  loading = false;
  loadError = '';
  selected: Quiz | null = null;

  readonly dateControl = new FormControl('', {
    nonNullable: true,
    validators: [Validators.required],
  });
  editing: Quiz | null = null;
  saving = false;
  formError = '';

  constructor(
    route: ActivatedRoute,
    private readonly quizzesApi: QuizzesApiService,
    private readonly permissionService: PermissionService,
    private readonly modalService: NgbModal,
    private readonly common: CommonService
  ) {
    this.kind = route.snapshot.data['kind'];
    this.labels = LABELS[this.kind];
  }

  ngOnInit(): void {
    this.breadCrumbItems = [{ label: 'Learncore' }, { label: this.labels.title, active: true }];
    this.loadQuizzes();
  }

  get canCreate(): boolean {
    return this.permissionService.can(
      this.kind === 'daily'
        ? PermissionCodes.TENANT_DAILY_QUIZ_CREATE
        : PermissionCodes.TENANT_WEEKLY_QUIZ_CREATE
    );
  }

  get canUpdate(): boolean {
    return this.permissionService.can(
      this.kind === 'daily'
        ? PermissionCodes.TENANT_DAILY_QUIZ_UPDATE
        : PermissionCodes.TENANT_WEEKLY_QUIZ_UPDATE
    );
  }

  get canDelete(): boolean {
    return this.permissionService.can(
      this.kind === 'daily'
        ? PermissionCodes.TENANT_DAILY_QUIZ_DELETE
        : PermissionCodes.TENANT_WEEKLY_QUIZ_DELETE
    );
  }

  loadQuizzes(): void {
    this.loading = true;
    this.loadError = '';
    this.quizzesApi
      .getQuizzes(this.kind, {
        page: this.pageIndex,
        size: this.pageSize,
        sortDirection: 'DESC',
        date: this.dateFilter || undefined,
      })
      .pipe(finalize(() => (this.loading = false)))
      .subscribe({
        next: ({ quizzes, total }) => {
          this.quizzes = quizzes;
          this.total = total;
          if (!quizzes.length && total && this.pageIndex > 0) {
            // The last quiz of the last page was deleted
            this.pageIndex--;
            this.loadQuizzes();
          }
        },
        error: (err) => {
          this.quizzes = [];
          this.total = 0;
          this.loadError = getApiErrorMessage(err, `Failed to load the ${this.labels.title}.`);
        },
      });
  }

  onDateFilter(date: string): void {
    this.dateFilter = date;
    this.pageIndex = 0;
    this.loadQuizzes();
  }

  onPage(event: PageEvent): void {
    this.pageIndex = event.pageIndex;
    this.pageSize = event.pageSize;
    this.loadQuizzes();
  }

  openForm(content: TemplateRef<unknown>, quiz: Quiz | null): void {
    this.editing = quiz;
    this.formError = '';
    this.dateControl.reset(quiz?.date ?? this.suggestedDate());
    this.modalService.open(content, { centered: true, backdrop: 'static' });
  }

  submitForm(modal: NgbModalRef): void {
    this.formError = '';
    if (this.dateControl.invalid) {
      this.dateControl.markAsTouched();
      return;
    }
    const date = this.dateControl.value;
    this.saving = true;
    const request = this.editing
      ? this.quizzesApi.updateQuiz(this.kind, this.editing.uuid, date)
      : this.quizzesApi.createQuiz(this.kind, date);
    request.pipe(finalize(() => (this.saving = false))).subscribe({
      next: (quiz) => {
        modal.close();
        if (!this.editing || this.selected?.uuid === quiz.uuid) {
          this.selected = quiz;
        }
        this.loadQuizzes();
      },
      error: (err) => {
        this.formError = getApiErrorMessage(err, `Failed to save the ${this.labels.name}.`);
      },
    });
  }

  async deleteQuiz(quiz: Quiz): Promise<void> {
    const confirmed = await this.common.confirmDelete(
      `Delete this ${this.labels.name}?`,
      `${this.formatPeriod(quiz)}: students will no longer see it, and this date cannot be used again. ` +
        'To plan it for another day, change its date instead.'
    );
    if (!confirmed) {
      return;
    }
    this.quizzesApi.deleteQuiz(this.kind, quiz.uuid).subscribe({
      next: () => {
        if (this.selected?.uuid === quiz.uuid) {
          this.selected = null;
        }
        this.loadQuizzes();
      },
      error: (err) =>
        this.common.showErrorAlert(
          'Error',
          getApiErrorMessage(err, `Failed to delete the ${this.labels.name}.`)
        ),
    });
  }

  status(quiz: Quiz): QuizStatus {
    const today = formatDate(new Date(), ISO_DATE, 'en-US');
    if (quiz.date > today) {
      return 'upcoming';
    }
    return this.lastDay(quiz) < today ? 'past' : 'current';
  }

  formatPeriod(quiz: Quiz): string {
    const first = formatDate(quiz.date, 'EEE d MMM y', 'en-US');
    return this.kind === 'daily'
      ? first
      : `${first} – ${formatDate(this.lastDay(quiz), 'EEE d MMM y', 'en-US')}`;
  }

  private lastDay(quiz: Quiz): string {
    return this.kind === 'daily' ? quiz.date : this.addDays(new Date(`${quiz.date}T00:00`), 6);
  }

  /** Tomorrow for a daily quiz, next Monday for an exam. */
  private suggestedDate(): string {
    const today = new Date();
    return this.addDays(today, this.kind === 'daily' ? 1 : (8 - today.getDay()) % 7 || 7);
  }

  private addDays(date: Date, days: number): string {
    return formatDate(
      new Date(date.getFullYear(), date.getMonth(), date.getDate() + days),
      ISO_DATE,
      'en-US'
    );
  }
}
