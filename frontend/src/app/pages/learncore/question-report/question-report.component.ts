import { DatePipe } from '@angular/common';
import { Component, OnDestroy, OnInit } from '@angular/core';
import { MatPaginatorModule, PageEvent } from '@angular/material/paginator';
import { DomSanitizer, SafeHtml } from '@angular/platform-browser';
import { RouterLink } from '@angular/router';
import { finalize, map, of, Subscription, switchMap } from 'rxjs';

import { PermissionCodes } from '../../../core/constants/permission-codes';
import { CommonService } from '../../../core/services/common.service';
import { PermissionService } from '../../../core/services/permission.service';
import { QuestionOptionApiService } from '../../../core/services/question-option-api.service';
import {
  QuestionReportsApiService,
  ReportStatus,
} from '../../../core/services/question-reports-api.service';
import { QuestionsApiService } from '../../../core/services/questions-api.service';
import { getApiErrorMessage } from '../../../core/utils/api-error.utils';
import { htmlToText } from '../../../core/utils/html.utils';
import { renderMath } from '../../../core/utils/math.utils';
import { GetQuestionResponse } from '../../../learncoreservices/models/get-question-response';
import { ReportedQuestionResponse } from '../../../learncoreservices/models/reported-question-response';
import { SharedModule } from '../../../shared/shared.module';

type Reason = NonNullable<ReportedQuestionResponse['mainReason']>;

interface QuestionDetail {
  question: GetQuestionResponse;
  text: SafeHtml;
  explanation: SafeHtml | null;
  options: { text: SafeHtml; imageUrl?: string; correct: boolean }[];
}

@Component({
  selector: 'app-question-report',
  standalone: true,
  imports: [DatePipe, MatPaginatorModule, RouterLink, SharedModule],
  templateUrl: './question-report.component.html',
  styleUrl: './question-report.component.scss',
})
export class QuestionReportComponent implements OnInit, OnDestroy {
  readonly breadCrumbItems = [{ label: 'Learncore' }, { label: 'Question reports', active: true }];
  readonly tabs: { status: ReportStatus; label: string; empty: string }[] = [
    { status: 'OPEN', label: 'Open', empty: 'No open report.' },
    { status: 'RESOLVED', label: 'Resolved', empty: 'No resolved report yet.' },
    { status: 'REJECTED', label: 'Rejected', empty: 'No rejected report yet.' },
  ];
  readonly reasonLabels: Record<Reason, string> = {
    WRONG_ANSWER: 'Wrong answer',
    UNCLEAR: 'Unclear text',
    UNREADABLE: 'Unreadable',
    UNFAIR_GRADE: 'Unfair grade',
    OTHER: 'Other',
  };
  readonly htmlToText = htmlToText;

  tab = this.tabs[0];
  rows: ReportedQuestionResponse[] = [];
  total = 0;
  pageIndex = 0;
  pageSize = 10;
  loading = false;
  loadError = '';

  selected: ReportedQuestionResponse | null = null;
  detail: QuestionDetail | null = null;
  detailLoading = false;
  detailError = '';
  closing = false;

  private listRequest?: Subscription;
  private detailRequest?: Subscription;

  constructor(
    private readonly reportsApi: QuestionReportsApiService,
    private readonly questionsApi: QuestionsApiService,
    private readonly optionsApi: QuestionOptionApiService,
    private readonly permissionService: PermissionService,
    private readonly sanitizer: DomSanitizer,
    private readonly common: CommonService
  ) {}

  ngOnInit(): void {
    this.loadReports();
  }

  ngOnDestroy(): void {
    this.listRequest?.unsubscribe();
    this.detailRequest?.unsubscribe();
  }

  get canReadQuestion(): boolean {
    return this.permissionService.can(PermissionCodes.TENANT_QUESTION_READ);
  }

  get canEditQuestion(): boolean {
    return (
      this.canReadQuestion && this.permissionService.can(PermissionCodes.TENANT_QUESTION_UPDATE)
    );
  }

  get canClose(): boolean {
    return (
      this.tab.status === 'OPEN' &&
      this.permissionService.can(PermissionCodes.TENANT_QUESTION_REPORT_UPDATE)
    );
  }

  /** Also the refresh: the selected question is closed, since its reports may have changed. */
  loadReports(): void {
    this.select(null);
    // A slow answer for the previous tab must not replace the new one
    this.listRequest?.unsubscribe();
    this.loading = true;
    this.loadError = '';
    this.listRequest = this.reportsApi
      .getReportedQuestions(this.tab.status, this.pageIndex, this.pageSize)
      .pipe(finalize(() => (this.loading = false)))
      .subscribe({
        next: (page) => {
          this.rows = page.content ?? [];
          this.total = page.totalElements ?? 0;
        },
        error: (err) => {
          this.rows = [];
          this.total = 0;
          this.loadError = getApiErrorMessage(err, 'Failed to load the question reports.');
        },
      });
  }

  showTab(tab: (typeof this.tabs)[number]): void {
    this.tab = tab;
    this.rows = [];
    this.total = 0;
    this.pageIndex = 0;
    this.loadReports();
  }

  onPage(event: PageEvent): void {
    this.pageIndex = event.pageIndex;
    this.pageSize = event.pageSize;
    this.loadReports();
  }

  select(row: ReportedQuestionResponse | null): void {
    this.detailRequest?.unsubscribe();
    this.selected = row;
    this.detail = null;
    this.detailError = '';
    if (!row || !this.canReadQuestion) {
      return;
    }
    this.detailLoading = true;
    this.detailRequest = this.questionsApi
      .getQuestion(row.questionUuid!)
      .pipe(
        switchMap((question) =>
          question.questionType === 'MCQ' || question.questionType === 'TRUE_OR_FALSE'
            ? this.optionsApi
                .getQuestionOptions({
                  questionUuid: question.uuid,
                  page: 0,
                  size: 100,
                  sortBy: 'id',
                  sortDirection: 'ASC',
                })
                .pipe(map((page) => ({ question, options: page.content ?? [] })))
            : of({ question, options: [] })
        ),
        finalize(() => (this.detailLoading = false))
      )
      .subscribe({
        next: ({ question, options }) =>
          (this.detail = {
            question,
            text: this.toHtml(question.questionText),
            explanation: question.explanation ? this.toHtml(question.explanation) : null,
            options: options.map((option) => ({
              text: this.toHtml(option.optionText),
              imageUrl: option.imageUrl,
              correct: option.correct === true,
            })),
          }),
        error: (err) =>
          (this.detailError = getApiErrorMessage(err, 'Failed to load the question.')),
      });
  }

  /** On small screens the panel is under the list; on large ones the list may be scrolled down. */
  showPanel(panel: HTMLElement): void {
    const top = panel.getBoundingClientRect().top;
    if (top < 0 || top > window.innerHeight / 2) {
      panel.scrollIntoView({ behavior: 'instant' });
    }
  }

  close(status: 'RESOLVED' | 'REJECTED'): void {
    if (!this.selected || this.closing) {
      return;
    }
    this.closing = true;
    this.reportsApi
      .closeReports(this.selected.questionUuid!, status)
      .pipe(finalize(() => (this.closing = false)))
      .subscribe({
        next: () => {
          if (this.tab.status !== 'OPEN') {
            return; // another tab was opened meanwhile
          }
          if (this.rows.length === 1 && this.pageIndex > 0) {
            this.pageIndex--;
          }
          this.loadReports();
        },
        error: (err) =>
          this.common.showErrorAlert(
            'Error',
            getApiErrorMessage(err, 'Failed to close the reports.')
          ),
      });
  }

  /** For questions, written by the staff. Never for the comments of the students. */
  private toHtml(html?: string): SafeHtml {
    return this.sanitizer.bypassSecurityTrustHtml(renderMath(html ?? ''));
  }
}
