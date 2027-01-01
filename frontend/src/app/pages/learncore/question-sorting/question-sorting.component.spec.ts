import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';

import { QuestionSortingComponent } from './question-sorting.component';

describe('QuestionSortingComponent', () => {
  let fixture: ComponentFixture<QuestionSortingComponent>;
  let http: HttpTestingController;

  const categories = (content: object[], totalPages = 1) =>
    http.expectOne((request) => request.url.endsWith('/categories')).flush({ content, totalPages });
  const questions = (content: object[]) => {
    const call = http.expectOne((request) => request.url.endsWith('/questions'));
    call.flush({ content, totalElements: content.length });
    fixture.detectChanges();
    return call.request.params;
  };

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [QuestionSortingComponent],
      providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([])],
    }).compileComponents();

    http = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(QuestionSortingComponent);
    fixture.detectChanges();
  });

  afterEach(() => http.verify());

  it('moves the selected questions to a competency', () => {
    // Two pages of categories: the server returns 100 at most
    categories([{ uuid: 'ca-0', name: 'Anglais' }, { uuid: 'ca-1', name: 'Calcul' }], 2);
    categories([{ uuid: 'ca-2', name: 'Pourcentages', competency: true, parentUuid: 'ca-1', questionCount: 3 }], 2);
    expect(questions([{ uuid: 'qu-1', questionText: 'One' }, { uuid: 'qu-2', questionText: 'Two' }]).get('categoryUuid'))
      .toBe('ca-1');
    expect(fixture.nativeElement.textContent).toContain('3 questions');

    const page = fixture.componentInstance;
    page.toggle('qu-2');
    page.targetUuid = 'ca-2';
    page.move();
    const call = http.expectOne((request) => request.method === 'PATCH');
    expect(call.request.url).toContain('/questions/category');
    expect(call.request.body).toEqual({ questionUuids: ['qu-2'], categoryUuid: 'ca-2' });
    call.flush(null);

    categories([{ uuid: 'ca-1', name: 'Calcul' }, { uuid: 'ca-2', name: 'Pourcentages', competency: true, parentUuid: 'ca-1', questionCount: 4 }]);
    questions([{ uuid: 'qu-1', questionText: 'One' }]);
    expect(page.selected.size).toBe(0);
    expect(fixture.nativeElement.textContent).toContain('1 question moved to Pourcentages.');
    expect(fixture.nativeElement.textContent).toContain('4 questions');
  });
});
