import {
  Component,
  ElementRef,
  OnDestroy,
  OnInit,
  ViewChild,
} from '@angular/core';
import { RouterLink } from '@angular/router';
import {
  EMPTY,
  Subject,
  expand,
  finalize,
  reduce,
  takeUntil,
} from 'rxjs';

import { CategoriesApiService } from '../../../core/services/categories-api.service';
import { QuestionImportApiService } from '../../../core/services/question-import-api.service';
import { getApiErrorMessage } from '../../../core/utils/api-error.utils';
import { CategoryResponse } from '../../../learncoreservices/models/category-response';
import { QuestionImportResponse } from '../../../learncoreservices/models/question-import-response';
import { SharedModule } from '../../../shared/shared.module';

interface ColumnHelp {
  columns: string;
  usedBy: string;
  description: string;
}

const CATEGORY_PAGE_SIZE = 100;

@Component({
  selector: 'app-import-question',
  standalone: true,
  imports: [RouterLink, SharedModule],
  templateUrl: './import-question.component.html',
  styleUrl: './import-question.component.scss',
})
export class ImportQuestionComponent implements OnInit, OnDestroy {
  @ViewChild('fileInput') fileInput?: ElementRef<HTMLInputElement>;

  readonly pageTitle = 'Import Questions';
  readonly breadCrumbItems = [
    { label: 'Learncore' },
    { label: 'Import Questions', active: true },
  ];

  file: File | null = null;
  uploading = false;
  downloading = false;
  errorMessage = '';
  result: QuestionImportResponse | null = null;

  categories: CategoryResponse[] = [];
  categoriesError = '';

  readonly columnHelp: ColumnHelp[] = [
    { columns: 'category', usedBy: 'All (required)', description: 'Category slug (see the list below). The name also works when only one category has it.' },
    { columns: 'language', usedBy: 'All (optional)', description: 'Language code, e.g. fr. When filled, the category must be in that language.' },
    { columns: 'question_type', usedBy: 'All (required)', description: 'MCQ, TRUE_OR_FALSE, STRUCTURAL or ESSAY.' },
    { columns: 'difficulty', usedBy: 'All (required)', description: 'EASY, MEDIUM, HARD or EXPERT.' },
    { columns: 'question_text', usedBy: 'All (required)', description: 'Write formulas between dollar signs, e.g. $\\frac{20}{100}$.' },
    { columns: 'question_image_url', usedBy: 'All (optional)', description: 'Web address of an image that is already online.' },
    { columns: 'option_1 … option_6', usedBy: 'MCQ, TRUE_OR_FALSE', description: 'MCQ needs at least two; add option_7 and more if needed. Leave empty for TRUE_OR_FALSE to get True / False (Vrai / Faux for French categories). An optional option_1_image_url column adds an image to an option.' },
    { columns: 'correct_options', usedBy: 'MCQ, TRUE_OR_FALSE', description: 'Number of the correct option. Separate several with |, e.g. 1|3.' },
    { columns: 'reference_answer', usedBy: 'STRUCTURAL, ESSAY', description: 'The ideal answer.' },
    { columns: 'grading_strategy', usedBy: 'STRUCTURAL, ESSAY', description: 'STRUCTURAL: EXACT_MATCH, KEYWORD_MATCH, RUBRIC or SEMANTIC_SIMILARITY. ESSAY: RUBRIC or AI.' },
    { columns: 'maximum_score', usedBy: 'STRUCTURAL, ESSAY', description: 'Points for a perfect answer. Criterion scores must add up to it.' },
    { columns: 'similarity_threshold', usedBy: 'SEMANTIC_SIMILARITY', description: 'Above 0, up to 1 (0.7 = 70% similar).' },
    { columns: 'answer_format, tolerance', usedBy: 'EXACT_MATCH', description: 'TEXT or NUMBER. Tolerance is the largest accepted difference, for NUMBER only.' },
    { columns: 'accepted_answers', usedBy: 'EXACT_MATCH, SEMANTIC_SIMILARITY', description: 'Other correct answers, separated by |.' },
    { columns: 'grading_instructions', usedBy: 'RUBRIC, AI', description: 'Optional guidance for the grader.' },
    { columns: 'criterion_1_title, _score, _description', usedBy: 'KEYWORD_MATCH, RUBRIC (optional for AI)', description: 'One group of columns per criterion: criterion_1_…, criterion_2_… and so on.' },
    { columns: 'criterion_1_keywords, _keyword_matching, _forbidden_keywords', usedBy: 'KEYWORD_MATCH', description: 'Keywords separated by |. Matching is ANY (one is enough) or ALL.' },
    { columns: 'explanation', usedBy: 'All (optional)', description: 'Shown to the learner after answering. Limited to 512 characters, formulas included.' },
  ];

  private readonly destroy$ = new Subject<void>();

  constructor(
    private readonly importApi: QuestionImportApiService,
    private readonly categoriesApi: CategoriesApiService
  ) {}

  ngOnInit(): void {
    this.loadCategories();
  }

  ngOnDestroy(): void {
    this.destroy$.next();
    this.destroy$.complete();
  }

  onFileSelected(event: Event): void {
    this.file = (event.target as HTMLInputElement).files?.[0] ?? null;
    this.errorMessage = '';
    this.result = null;
  }

  upload(): void {
    if (this.uploading) {
      return;
    }

    if (!this.file) {
      this.errorMessage = 'Choose a CSV file first.';
      return;
    }

    this.uploading = true;
    this.errorMessage = '';
    this.result = null;

    this.importApi
      .importQuestions(this.file)
      .pipe(
        finalize(() => {
          this.uploading = false;
          this.clearFile();
        }),
        takeUntil(this.destroy$)
      )
      .subscribe({
        next: result => (this.result = result),
        error: error => {
          this.errorMessage = getApiErrorMessage(
            error,
            'The file could not be sent. If you edited it after choosing it, choose it again.'
          );
        },
      });
  }

  downloadTemplate(): void {
    if (this.downloading) {
      return;
    }

    this.downloading = true;
    this.errorMessage = '';

    this.importApi
      .downloadTemplate()
      .pipe(
        finalize(() => (this.downloading = false)),
        takeUntil(this.destroy$)
      )
      .subscribe({
        next: blob => {
          const url = URL.createObjectURL(blob);
          const link = document.createElement('a');
          link.href = url;
          link.download = 'question-import-template.csv';
          link.click();
          URL.revokeObjectURL(url);
        },
        error: () => {
          this.errorMessage = 'The sample file could not be downloaded.';
        },
      });
  }

  /*
   * Browsers refuse to re-send a file that changed on disk after it was chosen.
   * Clearing the input makes the user choose the corrected file again.
   */
  private clearFile(): void {
    this.file = null;

    if (this.fileInput) {
      this.fileInput.nativeElement.value = '';
    }
  }

  private loadCategories(): void {
    const page = (number: number) =>
      this.categoriesApi.getCategories({
        page: number,
        size: CATEGORY_PAGE_SIZE,
        sortBy: 'name',
        sortDirection: 'ASC',
      });

    page(0)
      .pipe(
        expand((response, index) =>
          index + 1 < (response.totalPages ?? 0) ? page(index + 1) : EMPTY
        ),
        reduce(
          (all, response) => all.concat(response.content ?? []),
          [] as CategoryResponse[]
        ),
        takeUntil(this.destroy$)
      )
      .subscribe({
        next: categories => (this.categories = categories),
        error: error => {
          this.categoriesError = getApiErrorMessage(
            error,
            'Categories could not be loaded.'
          );
        },
      });
  }
}
