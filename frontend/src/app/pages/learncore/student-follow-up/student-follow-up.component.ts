import { DatePipe, DecimalPipe, NgTemplateOutlet } from '@angular/common';
import { Component, OnDestroy, OnInit } from '@angular/core';
import { MatPaginatorModule, PageEvent } from '@angular/material/paginator';
import { finalize, Subscription } from 'rxjs';

import {
  FollowUpStatus,
  StudentFollowUpApiService,
} from '../../../core/services/student-follow-up-api.service';
import { getApiErrorMessage } from '../../../core/utils/api-error.utils';
import { LastActivity } from '../../../learncoreservices/models/last-activity';
import { Row } from '../../../learncoreservices/models/row';
import { StudentProgressResponse } from '../../../learncoreservices/models/student-progress-response';
import { SharedModule } from '../../../shared/shared.module';

@Component({
  selector: 'app-student-follow-up',
  standalone: true,
  imports: [DatePipe, DecimalPipe, MatPaginatorModule, NgTemplateOutlet, SharedModule],
  templateUrl: './student-follow-up.component.html',
  styleUrl: './student-follow-up.component.scss',
})
export class StudentFollowUpComponent implements OnInit, OnDestroy {
  readonly breadCrumbItems = [
    { label: 'Learncore' },
    { label: 'Student follow-up', active: true },
  ];
  readonly totals: { status: FollowUpStatus; label: string; badge: string; color: string }[] = [
    { status: 'INACTIVE', label: 'Inactive for 3 days or more', badge: 'Inactive', color: 'danger' },
    { status: 'BEHIND', label: 'Behind on their programme', badge: 'Behind', color: 'warning' },
    { status: 'ON_TRACK', label: 'On track', badge: 'On track', color: 'success' },
    { status: 'NO_GOAL', label: 'No goal set yet', badge: 'No goal', color: 'secondary' },
  ];
  readonly quizLabels: Record<NonNullable<LastActivity['sessionType']>, string> = {
    TRAINING: 'Training',
    DAILY: 'Daily quiz',
    WEEKLY: 'Weekly exam',
    LESSON: 'Lesson quiz',
    DIAGNOSTIC: 'Starting test',
  };

  /** Null shows every student. */
  status: FollowUpStatus | null = null;
  summary: Partial<Record<FollowUpStatus, number>> = {};
  rows: Row[] = [];
  total = 0;
  pageIndex = 0;
  pageSize = 25;
  loading = false;
  loadError = '';

  selected: Row | null = null;
  progress: StudentProgressResponse | null = null;
  progressLoading = false;
  progressError = '';

  private listRequest?: Subscription;
  private progressRequest?: Subscription;

  constructor(private readonly api: StudentFollowUpApiService) {}

  ngOnInit(): void {
    this.loadStudents();
  }

  ngOnDestroy(): void {
    this.listRequest?.unsubscribe();
    this.progressRequest?.unsubscribe();
  }

  /** Also the refresh: the panel is closed, since its student may have left the page. */
  loadStudents(): void {
    this.select(null);
    // A slow answer for the previous filter must not replace the new one
    this.listRequest?.unsubscribe();
    this.loading = true;
    this.loadError = '';
    this.listRequest = this.api
      .getFollowUp(this.status, this.pageIndex, this.pageSize)
      .pipe(finalize(() => (this.loading = false)))
      .subscribe({
        next: (response) => {
          this.summary = response.summary ?? {};
          this.rows = response.students?.content ?? [];
          this.total = response.students?.totalElements ?? 0;
        },
        error: (err) => {
          this.summary = {};
          this.rows = [];
          this.total = 0;
          this.loadError = getApiErrorMessage(err, 'Failed to load the students.');
        },
      });
  }

  /** The same total again shows everyone. */
  filter(status: FollowUpStatus | null): void {
    this.status = status === this.status ? null : status;
    this.pageIndex = 0;
    this.loadStudents();
  }

  onPage(event: PageEvent): void {
    this.pageIndex = event.pageSize === this.pageSize ? event.pageIndex : 0;
    this.pageSize = event.pageSize;
    this.loadStudents();
  }

  select(row: Row | null): void {
    this.progressRequest?.unsubscribe();
    this.selected = row;
    this.progress = null;
    this.progressError = '';
    if (!row) {
      return;
    }
    this.progressLoading = true;
    this.progressRequest = this.api
      .getProgress(row.uuid!)
      .pipe(finalize(() => (this.progressLoading = false)))
      .subscribe({
        next: (progress) => (this.progress = progress),
        error: (err) =>
          (this.progressError = getApiErrorMessage(err, 'Failed to load this student.')),
      });
  }

  /** On small screens the panel is under the list; on large ones the list may be scrolled down. */
  showPanel(panel: HTMLElement): void {
    const top = panel.getBoundingClientRect().top;
    if (top < 0 || top > window.innerHeight / 2) {
      panel.scrollIntoView({ behavior: 'instant' });
    }
  }

  totalOf(status?: FollowUpStatus) {
    return this.totals.find((total) => total.status === status);
  }

  examLabel(row: Row): string {
    if (!row.examDate) {
      return 'Unknown';
    }
    const days = this.daysAgo(row.examDate);
    if (days > 0) {
      return 'Passed';
    }
    return days === 0 ? 'Today' : days === -1 ? '1 day' : `${-days} days`;
  }

  activityLabel(row: Row): string {
    if (!row.lastActivityAt) {
      return 'Never';
    }
    const days = this.daysAgo(row.lastActivityAt);
    return days <= 0 ? 'Today' : days === 1 ? 'Yesterday' : `${days} days ago`;
  }

  /** Opens the mail app; nothing is sent from here. */
  mailTo(email?: string): string {
    return `mailto:${encodeURIComponent(email ?? '').replace('%40', '@')}`;
  }

  /** Calendar days, whatever the time. UTC because a day is not always 24 hours long. */
  private daysAgo(isoDate: string): number {
    const [year, month, day] = isoDate.slice(0, 10).split('-').map(Number);
    const now = new Date();
    const today = Date.UTC(now.getFullYear(), now.getMonth(), now.getDate());
    return Math.round((today - Date.UTC(year, month - 1, day)) / 86_400_000);
  }
}
