import { Component, Input, OnChanges, SimpleChanges, TemplateRef } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { MatPaginatorModule, PageEvent } from '@angular/material/paginator';
import { NgbModal, NgbModalRef } from '@ng-bootstrap/ng-bootstrap';
import { Subscription, catchError, concatMap, finalize, from, of, toArray } from 'rxjs';

import { PermissionCodes } from '../../../core/constants/permission-codes';
import { CategoriesApiService } from '../../../core/services/categories-api.service';
import { CommonService } from '../../../core/services/common.service';
import { PermissionService } from '../../../core/services/permission.service';
import { QuestionsApiService } from '../../../core/services/questions-api.service';
import {
  Quiz,
  QuizKind,
  QuizQuestion,
  QuizzesApiService,
} from '../../../core/services/quizzes-api.service';
import { getApiErrorMessage } from '../../../core/utils/api-error.utils';
import { htmlToText } from '../../../core/utils/html.utils';
import { CategoryResponse } from '../../../learncoreservices/models/category-response';
import { FindQuestionsQuery } from '../../../learncoreservices/models/find-questions-query';
import { GetQuestionResponse } from '../../../learncoreservices/models/get-question-response';

/** The questions of one daily quiz or weekly exam: add from the bank, reorder and remove. */
@Component({
  selector: 'app-quiz-questions-panel',
  standalone: true,
  imports: [FormsModule, MatPaginatorModule],
  templateUrl: './quiz-questions-panel.component.html',
})
export class QuizQuestionsPanelComponent implements OnChanges {
  @Input({ required: true }) kind!: QuizKind;
  @Input({ required: true }) quiz!: Quiz;
  @Input() canUpdate = false;

  readonly htmlToText = htmlToText;
  readonly questionTypes = [
    { value: 'MCQ', label: 'Multiple choice' },
    { value: 'TRUE_OR_FALSE', label: 'True / false' },
    { value: 'STRUCTURAL', label: 'Short answer' },
    { value: 'ESSAY', label: 'Essay' },
  ] as const;

  questions: QuizQuestion[] = [];
  loading = false;
  loadError = '';
  /** A change is being saved: the others wait, because each one renumbers the questions. */
  changing = false;

  // Question bank
  categories: CategoryResponse[] = [];
  search: Pick<FindQuestionsQuery, 'questionText' | 'questionType' | 'categoryUuid'> = {};
  bank: GetQuestionResponse[] = [];
  bankTotal = 0;
  bankPage = 0;
  readonly bankPageSize = 25;
  bankLoading = false;
  bankError = '';
  /** Ticked questions, kept when the search or the page changes, in the order they were ticked. */
  readonly picked = new Map<string, GetQuestionResponse>();
  adding = false;
  addErrors: string[] = [];

  private questionsRequest?: Subscription;
  private bankRequest?: Subscription;

  constructor(
    private readonly quizzesApi: QuizzesApiService,
    private readonly questionsApi: QuestionsApiService,
    private readonly categoriesApi: CategoriesApiService,
    private readonly permissionService: PermissionService,
    private readonly modalService: NgbModal,
    private readonly common: CommonService
  ) {}

  ngOnChanges(changes: SimpleChanges): void {
    if (changes['quiz'] && changes['quiz'].previousValue?.uuid !== this.quiz.uuid) {
      this.questions = [];
      this.loadQuestions();
    }
  }

  get canAdd(): boolean {
    return this.canUpdate && this.permissionService.can(PermissionCodes.TENANT_QUESTION_READ);
  }

  loadQuestions(): void {
    this.questionsRequest?.unsubscribe();
    this.loading = true;
    this.loadError = '';
    this.questionsRequest = this.quizzesApi
      .getQuestions(this.kind, this.quiz.uuid)
      .pipe(finalize(() => (this.loading = false)))
      .subscribe({
        next: (questions) => (this.questions = questions),
        error: (err) => {
          this.questions = [];
          this.loadError = getApiErrorMessage(err, 'Failed to load the questions.');
        },
      });
  }

  moveQuestion(question: QuizQuestion, input: HTMLInputElement): void {
    const position = Math.round(Number(input.value));
    const isValid = position >= 1 && position <= this.questions.length;
    if (!isValid || position === question.displayOrder) {
      input.value = String(question.displayOrder ?? '');
      return;
    }
    this.changing = true;
    this.quizzesApi
      .moveQuestion(this.kind, question.id!, position)
      .pipe(finalize(() => (this.changing = false)))
      .subscribe({
        next: () => this.loadQuestions(),
        error: (err) => {
          input.value = String(question.displayOrder ?? '');
          this.common.showErrorAlert('Error', getApiErrorMessage(err, 'Failed to move the question.'));
        },
      });
  }

  removeQuestion(question: QuizQuestion): void {
    this.changing = true;
    this.quizzesApi
      .removeQuestion(this.kind, question.id!)
      .pipe(finalize(() => (this.changing = false)))
      .subscribe({
        next: () => this.loadQuestions(),
        error: (err) =>
          this.common.showErrorAlert(
            'Error',
            getApiErrorMessage(err, 'Failed to remove the question.')
          ),
      });
  }

  openBank(content: TemplateRef<unknown>): void {
    this.picked.clear();
    this.addErrors = [];
    this.search = {};
    if (!this.categories.length && this.permissionService.can(PermissionCodes.TENANT_CATEGORY_READ)) {
      this.categoriesApi
        .getCategories({ page: 0, size: 100, sortBy: 'name', sortDirection: 'ASC' })
        .subscribe({ next: (page) => (this.categories = page.content ?? []), error: () => {} });
    }
    this.searchBank();
    this.common.openModal(this.modalService, content);
  }

  searchBank(page = 0): void {
    this.bankRequest?.unsubscribe();
    this.bankPage = page;
    this.bankLoading = true;
    this.bankError = '';
    this.bankRequest = this.questionsApi
      .getQuestions({
        ...this.search,
        questionText: this.search.questionText?.trim(),
        page,
        size: this.bankPageSize,
        sortBy: 'createdDate',
        sortDirection: 'DESC',
      })
      .pipe(finalize(() => (this.bankLoading = false)))
      .subscribe({
        next: (result) => {
          this.bank = result.content ?? [];
          this.bankTotal = result.totalElements ?? 0;
        },
        error: (err) => {
          this.bank = [];
          this.bankTotal = 0;
          this.bankError = getApiErrorMessage(err, 'Failed to load the questions.');
        },
      });
  }

  onBankPage(event: PageEvent): void {
    this.searchBank(event.pageIndex);
  }

  /** Why the question cannot be ticked, or an empty text when it can. */
  blockedReason(question: GetQuestionResponse): string {
    if (this.questions.some((assigned) => assigned.questionUuid === question.uuid)) {
      return 'Already in this quiz';
    }
    const isWritten = question.questionType === 'STRUCTURAL' || question.questionType === 'ESSAY';
    return this.kind === 'daily' && isWritten ? 'Weekly exam only' : '';
  }

  togglePicked(question: GetQuestionResponse): void {
    if (!this.picked.delete(question.uuid!)) {
      this.picked.set(question.uuid!, question);
    }
  }

  typeLabel(type?: string): string {
    return this.questionTypes.find((item) => item.value === type)?.label ?? '—';
  }

  addPicked(modal: NgbModalRef): void {
    this.adding = true;
    this.addErrors = [];
    from([...this.picked.values()])
      .pipe(
        // One at a time, to keep the order in which they were ticked
        concatMap((question) =>
          this.quizzesApi.addQuestion(this.kind, this.quiz.uuid, question.uuid!).pipe(
            catchError((err) => {
              const reason = getApiErrorMessage(err, 'Failed to add the question.');
              this.addErrors.push(`${htmlToText(question.questionText, 60)}: ${reason}`);
              return of(null);
            })
          )
        ),
        toArray(),
        finalize(() => (this.adding = false))
      )
      .subscribe(() => {
        this.picked.clear();
        this.loadQuestions();
        if (!this.addErrors.length) {
          modal.close();
        }
      });
  }
}
