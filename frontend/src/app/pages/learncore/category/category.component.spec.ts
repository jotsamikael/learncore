import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideNoopAnimations } from '@angular/platform-browser/animations';
import { provideRouter } from '@angular/router';

import { CategoryComponent } from './category.component';

describe('CategoryComponent', () => {
  let fixture: ComponentFixture<CategoryComponent>;
  let http: HttpTestingController;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [CategoryComponent],
      providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([]), provideNoopAnimations()],
    }).compileComponents();

    http = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(CategoryComponent);
    fixture.detectChanges();
  });

  it('creates a competency only under a parent', () => {
    const page = fixture.componentInstance;
    const modal = { close: () => {} } as never;
    const sent = (parentUuid: string | null) => {
      page.createForm.setValue({
        name: 'N', slug: 'n', description: 'D', parentUuid, competency: true, languageUuid: null,
      });
      page.submitCreate(modal);
      const call = http.expectOne((request) => request.method === 'POST');
      call.flush({});
      return (call.request.body as FormData).get('competency');
    };
    expect(sent('ca-1')).toBe('true');
    expect(sent(null)).toBe('false');
  });
});
