import { TitleCasePipe } from '@angular/common';
import { Component, OnDestroy, OnInit } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { MatPaginatorModule, PageEvent } from '@angular/material/paginator';
import { DomSanitizer, SafeHtml } from '@angular/platform-browser';
import { RouterLink } from '@angular/router';
import { finalize, Subscription } from 'rxjs';

import { PermissionCodes } from '../../../core/constants/permission-codes';
import { CategoriesApiService } from '../../../core/services/categories-api.service';
import { PermissionService } from '../../../core/services/permission.service';
import { QuestionsApiService } from '../../../core/services/questions-api.service';
import { getApiErrorMessage } from '../../../core/utils/api-error.utils';
import { renderMath } from '../../../core/utils/math.utils';
import { CategoryResponse } from '../../../learncoreservices/models/category-response';
import { SharedModule } from '../../../shared/shared.module';

interface QuestionRow {
  uuid: string;
  text: SafeHtml;
  difficulty: string;
}

/** Moves the questions of a subject into its competencies, several at a time. */
@Component({
  selector: 'app-question-sorting',
  standalone: true,
  imports: [FormsModule, MatPaginatorModule, RouterLink, SharedModule, TitleCasePipe],
  templateUrl: './question-sorting.component.html',
  styleUrl: './question-sorting.component.scss',
})
export class QuestionSortingComponent implements OnInit, OnDestroy {
  /** Under this number, students soon see the same questions again. */
  readonly minQuestions = 20;
  readonly breadCrumbItems = [
    { label: 'Learncore' },
    { label: 'Sort questions by competency', active: true },
  ];

  subjects: CategoryResponse[] = [];
  subjectUuid = '';
  /** The category whose questions are listed: the subject itself, or one of its competencies. */
  sourceUuid = '';
  targetUuid = '';
  search = '';

  rows: QuestionRow[] = [];
  readonly selected = new Set<string>();
  total = 0;
  pageIndex = 0;
  pageSize = 25;

  categoriesLoading = false;
  categoriesError = '';
  loading = false;
  loadError = '';
  moving = false;
  moveError = '';
  moved = '';

  private categories: CategoryResponse[] = [];
  private categoriesRequest?: Subscription;
  private listRequest?: Subscription;

  constructor(
    private readonly categoriesApi: CategoriesApiService,
    private readonly questionsApi: QuestionsApiService,
    private readonly permissionService: PermissionService,
    private readonly sanitizer: DomSanitizer
  ) {}

  ngOnInit(): void {
    this.loadCategories();
  }

  ngOnDestroy(): void {
    this.categoriesRequest?.unsubscribe();
    this.listRequest?.unsubscribe();
  }

  get subject(): CategoryResponse | undefined {
    return this.subjects.find((subject) => subject.uuid === this.subjectUuid);
  }

  get competencies(): CategoryResponse[] {
    return this.categories.filter(
      (category) => category.competency && category.parentUuid === this.subjectUuid
    );
  }

  get canCreateCompetency(): boolean {
    return this.permissionService.can(PermissionCodes.TENANT_CATEGORY_CREATE);
  }

  get allSelected(): boolean {
    return this.rows.length > 0 && this.selected.size === this.rows.length;
  }

  /** Also the refresh: the numbers change after each move. */
  loadCategories(): void {
    this.categoriesRequest?.unsubscribe();
    this.categoriesLoading = true;
    this.categoriesError = '';
    this.categoriesRequest = this.categoriesApi
      .getAllCategories()
      .pipe(finalize(() => (this.categoriesLoading = false)))
      .subscribe({
        next: (categories) => {
          this.categories = categories;
          this.subjects = categories.filter((category) => !category.competency);
          if (!this.subject) {
            // Starts where there is something to sort
            const first =
              this.subjects.find((subject) =>
                categories.some((other) => other.competency && other.parentUuid === subject.uuid)
              ) ?? this.subjects[0];
            this.showSubject(first?.uuid ?? '');
          }
        },
        error: (err) =>
          (this.categoriesError = getApiErrorMessage(err, 'Failed to load the categories.')),
      });
  }

  refresh(): void {
    this.moved = '';
    this.loadCategories();
    this.loadQuestions();
  }

  showSubject(uuid: string): void {
    this.subjectUuid = uuid;
    this.search = '';
    this.showSource(uuid);
  }

  showSource(uuid: string): void {
    this.sourceUuid = uuid;
    this.targetUuid = '';
    this.moved = '';
    this.showFirstPage();
  }

  showFirstPage(): void {
    this.pageIndex = 0;
    this.loadQuestions();
  }

  onPage(event: PageEvent): void {
    this.pageIndex = event.pageSize === this.pageSize ? event.pageIndex : 0;
    this.pageSize = event.pageSize;
    this.loadQuestions();
  }

  toggle(uuid: string): void {
    if (!this.selected.delete(uuid)) {
      this.selected.add(uuid);
    }
  }

  toggleAll(): void {
    const all = this.allSelected;
    this.selected.clear();
    if (!all) {
      this.rows.forEach((row) => this.selected.add(row.uuid));
    }
  }

  move(): void {
    if (!this.selected.size || !this.targetUuid || this.moving) {
      return;
    }
    const uuids = [...this.selected];
    const source = this.sourceUuid;
    const target = this.categories.find((category) => category.uuid === this.targetUuid);
    this.moving = true;
    this.moveError = '';
    this.moved = '';
    this.questionsApi
      .moveQuestions(uuids, this.targetUuid)
      .pipe(finalize(() => (this.moving = false)))
      .subscribe({
        next: () => {
          const count = uuids.length === 1 ? '1 question' : `${uuids.length} questions`;
          this.moved = `${count} moved to ${target?.name}.`;
          this.loadCategories();
          if (source !== this.sourceUuid) {
            return; // another list was opened meanwhile
          }
          if (uuids.length === this.rows.length && this.pageIndex > 0) {
            this.pageIndex--; // the last page may be empty now
          }
          this.loadQuestions();
        },
        error: (err) =>
          (this.moveError = getApiErrorMessage(err, 'Failed to move the questions.')),
      });
  }

  private loadQuestions(): void {
    // A slow answer for the previous list must not replace the new one
    this.listRequest?.unsubscribe();
    this.selected.clear();
    this.loadError = '';
    this.moveError = '';
    if (!this.sourceUuid) {
      this.rows = [];
      this.total = 0;
      return;
    }
    this.loading = true;
    this.listRequest = this.questionsApi
      .getQuestions({
        categoryUuid: this.sourceUuid,
        questionText: this.search.trim() || undefined,
        page: this.pageIndex,
        size: this.pageSize,
        sortBy: 'id',
        sortDirection: 'ASC',
      })
      .pipe(finalize(() => (this.loading = false)))
      .subscribe({
        next: (page) => {
          this.rows = (page.content ?? []).map((question) => ({
            uuid: question.uuid!,
            // Written by the staff in the editor
            text: this.sanitizer.bypassSecurityTrustHtml(renderMath(question.questionText ?? '')),
            difficulty: question.difficultyLevel ?? '',
          }));
          this.total = page.totalElements ?? 0;
        },
        error: (err) => {
          this.rows = [];
          this.total = 0;
          this.loadError = getApiErrorMessage(err, 'Failed to load the questions.');
        },
      });
  }
}
