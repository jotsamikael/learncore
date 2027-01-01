import { Component, OnInit, TemplateRef } from '@angular/core';
import { FormControl, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { NgbModal, NgbModalRef } from '@ng-bootstrap/ng-bootstrap';
import { finalize } from 'rxjs';

import { PermissionCodes } from '../../../core/constants/permission-codes';
import { CategoriesApiService } from '../../../core/services/categories-api.service';
import { CommonService } from '../../../core/services/common.service';
import { MiniGamesApiService } from '../../../core/services/mini-games-api.service';
import { PermissionService } from '../../../core/services/permission.service';
import { getApiErrorMessage } from '../../../core/utils/api-error.utils';
import { AdminMiniGameResponse } from '../../../learncoreservices/models/admin-mini-game-response';
import { CalculationSettings } from '../../../learncoreservices/models/calculation-settings';
import { CategoryResponse } from '../../../learncoreservices/models/category-response';
import { CreateMiniGameRequest } from '../../../learncoreservices/models/create-mini-game-request';
import { UpdateMiniGameRequest } from '../../../learncoreservices/models/update-mini-game-request';
import { SharedModule } from '../../../shared/shared.module';

type GameType = CreateMiniGameRequest['type'];
type Operation = CalculationSettings['operations'][number];

@Component({
  selector: 'app-mini-games',
  standalone: true,
  imports: [ReactiveFormsModule, SharedModule],
  templateUrl: './mini-games.component.html',
})
export class MiniGamesComponent implements OnInit {
  readonly breadCrumbItems = [{ label: 'Learncore' }, { label: 'Mini-games', active: true }];
  readonly operations: { value: Operation; label: string; symbol: string }[] = [
    { value: 'ADDITION', label: 'Addition', symbol: '+' },
    { value: 'SUBTRACTION', label: 'Subtraction', symbol: '−' },
    { value: 'MULTIPLICATION', label: 'Multiplication', symbol: '×' },
    { value: 'DIVISION', label: 'Division', symbol: '÷' },
  ];

  games: AdminMiniGameResponse[] = [];
  categories: CategoryResponse[] = [];
  loading = false;
  loadError = '';

  editing: AdminMiniGameResponse | null = null;
  submitted = false;
  saving = false;
  formError = '';

  readonly form = new FormGroup({
    name: new FormControl('', {
      nonNullable: true,
      validators: [Validators.required, Validators.pattern(/\S/), Validators.maxLength(100)],
    }),
    type: new FormControl<GameType>('SPEED_QUIZ', { nonNullable: true }),
    durationSeconds: new FormControl<number | null>(60, [
      Validators.required,
      Validators.min(10),
      Validators.max(3600),
      Validators.pattern(/^\d+$/),
    ]),
    displayOrder: new FormControl<number | null>(null, [
      Validators.min(0),
      Validators.max(1000),
      Validators.pattern(/^\d+$/),
    ]),
    categoryUuid: new FormControl('', { nonNullable: true }),
    operations: new FormControl<Operation[]>([], { nonNullable: true }),
    maxNumber: new FormControl<number | null>(100, [
      Validators.required,
      Validators.min(2),
      Validators.max(10_000),
      Validators.pattern(/^\d+$/),
    ]),
  });

  constructor(
    private readonly miniGamesApi: MiniGamesApiService,
    private readonly categoriesApi: CategoriesApiService,
    private readonly permissionService: PermissionService,
    private readonly modalService: NgbModal,
    private readonly common: CommonService
  ) {}

  ngOnInit(): void {
    this.loadGames();
    if (this.permissionService.can(PermissionCodes.TENANT_CATEGORY_READ)) {
      this.categoriesApi
        .getCategories({ page: 0, size: 100, sortBy: 'name', sortDirection: 'ASC' })
        .subscribe({ next: (page) => (this.categories = page.content ?? []), error: () => {} });
    }
  }

  get canCreate(): boolean {
    return this.permissionService.can(PermissionCodes.TENANT_MINI_GAME_CREATE);
  }

  get canUpdate(): boolean {
    return this.permissionService.can(PermissionCodes.TENANT_MINI_GAME_UPDATE);
  }

  get canDelete(): boolean {
    return this.permissionService.can(PermissionCodes.TENANT_MINI_GAME_DELETE);
  }

  get isCalculation(): boolean {
    return this.form.controls.type.value === 'CALCULATION';
  }

  /** The game's own category may be missing from the list when there are more than 100. */
  get categoryChoices(): CategoryResponse[] {
    const current = this.editing?.speedQuiz;
    return !current?.categoryUuid || this.categories.some((c) => c.uuid === current.categoryUuid)
      ? this.categories
      : [{ uuid: current.categoryUuid, name: current.categoryName }, ...this.categories];
  }

  loadGames(): void {
    this.loading = true;
    this.loadError = '';
    this.miniGamesApi
      .getGames()
      .pipe(finalize(() => (this.loading = false)))
      .subscribe({
        next: (games) => (this.games = games),
        error: (err) => {
          this.games = [];
          this.loadError = getApiErrorMessage(err, 'Failed to load the mini-games.');
        },
      });
  }

  describe(game: AdminMiniGameResponse): string {
    if (game.type === 'SPEED_QUIZ') {
      return game.speedQuiz?.categoryName ?? 'All categories';
    }
    const symbols = this.operations
      .filter((operation) => game.calculation?.operations?.includes(operation.value))
      .map((operation) => operation.symbol)
      .join(' ');
    return `${symbols} with numbers up to ${game.calculation?.maxNumber}`;
  }

  openForm(content: TemplateRef<unknown>, game: AdminMiniGameResponse | null): void {
    this.editing = game;
    this.submitted = false;
    this.formError = '';
    this.form.reset({
      name: game?.name ?? '',
      type: game?.type ?? 'SPEED_QUIZ',
      durationSeconds: game?.durationSeconds ?? 60,
      displayOrder: game?.displayOrder ?? null,
      categoryUuid: game?.speedQuiz?.categoryUuid ?? '',
      operations: game?.calculation?.operations ?? [],
      maxNumber: game?.calculation?.maxNumber ?? 100,
    });
    // The API never changes the type of an existing game
    if (game) {
      this.form.controls.type.disable();
    } else {
      this.form.controls.type.enable();
    }
    this.onTypeChange();
    this.modalService.open(content, { centered: true, backdrop: 'static' });
  }

  /** A hidden field must not block the form. */
  onTypeChange(): void {
    if (this.isCalculation) {
      this.form.controls.maxNumber.enable();
    } else {
      this.form.controls.maxNumber.disable();
    }
  }

  toggleOperation(operation: Operation): void {
    const control = this.form.controls.operations;
    control.setValue(
      control.value.includes(operation)
        ? control.value.filter((value) => value !== operation)
        : [...control.value, operation]
    );
  }

  submitForm(modal: NgbModalRef): void {
    this.submitted = true;
    this.formError = '';
    const value = this.form.getRawValue();
    if (this.form.invalid || (this.isCalculation && !value.operations.length)) {
      return;
    }
    const body: UpdateMiniGameRequest = {
      name: value.name.trim(),
      durationSeconds: value.durationSeconds!,
      displayOrder: value.displayOrder ?? undefined,
      ...(this.isCalculation
        ? { calculation: { operations: value.operations, maxNumber: value.maxNumber! } }
        : { speedQuiz: { categoryUuid: value.categoryUuid || undefined } }),
    };
    this.saving = true;
    const request = this.editing
      ? this.miniGamesApi.updateGame(this.editing.uuid!, body)
      : this.miniGamesApi.createGame({ ...body, type: value.type });
    request.pipe(finalize(() => (this.saving = false))).subscribe({
      next: () => {
        modal.close();
        this.loadGames();
      },
      error: (err) => {
        this.formError = getApiErrorMessage(err, 'Failed to save the mini-game.');
      },
    });
  }

  async deleteGame(game: AdminMiniGameResponse): Promise<void> {
    const confirmed = await this.common.confirmDelete(
      'Delete this mini-game?',
      `Students will no longer see "${game.name}". The results already saved are kept.`
    );
    if (!confirmed) {
      return;
    }
    this.miniGamesApi.deleteGame(game.uuid!).subscribe({
      next: () => this.loadGames(),
      error: (err) =>
        this.common.showErrorAlert(
          'Error',
          getApiErrorMessage(err, 'Failed to delete the mini-game.')
        ),
    });
  }
}
