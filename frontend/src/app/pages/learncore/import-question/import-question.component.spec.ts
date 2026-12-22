import { provideHttpClient } from '@angular/common/http';
import {
  HttpTestingController,
  provideHttpClientTesting,
} from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';

import { ImportQuestionComponent } from './import-question.component';

describe('ImportQuestionComponent', () => {
  let component: ImportQuestionComponent;
  let fixture: ComponentFixture<ImportQuestionComponent>;
  let http: HttpTestingController;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [ImportQuestionComponent],
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        provideRouter([]),
      ],
    }).compileComponents();

    fixture = TestBed.createComponent(ImportQuestionComponent);
    component = fixture.componentInstance;
    http = TestBed.inject(HttpTestingController);
    fixture.detectChanges();
  });

  it('loads every page of categories', () => {
    const page = (n: number) =>
      http.expectOne(r => r.url.endsWith('/categories') && r.params.get('page') === String(n));

    page(0).flush({ content: [{ uuid: 'a', slug: 'a' }], totalPages: 2 });
    page(1).flush({ content: [{ uuid: 'b', slug: 'b' }], totalPages: 2 });

    expect(component.categories.map(c => c.slug)).toEqual(['a', 'b']);
  });

  it('shows the row errors returned by the import', () => {
    component.file = new File(['x'], 'questions.csv');
    component.upload();

    http.expectOne(r => r.url.endsWith('/questions/import')).flush({
      totalRows: 1,
      importedCount: 0,
      skippedRows: [],
      errors: [{ row: 2, column: 'category', message: 'This is required' }],
    });
    fixture.detectChanges();

    expect(fixture.nativeElement.textContent).toContain('Nothing was imported.');
    expect(fixture.nativeElement.textContent).toContain('This is required');
    expect(component.uploading).toBeFalse();
  });
});
