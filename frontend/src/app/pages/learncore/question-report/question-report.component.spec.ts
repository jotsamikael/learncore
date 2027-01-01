import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';

import { QuestionReportComponent } from './question-report.component';

describe('QuestionReportComponent', () => {
  let fixture: ComponentFixture<QuestionReportComponent>;
  let http: HttpTestingController;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [QuestionReportComponent],
      providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([])],
    }).compileComponents();

    http = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(QuestionReportComponent);
    fixture.detectChanges();
  });

  it('lists the open reports first', () => {
    http
      .expectOne((request) => request.params.get('status') === 'OPEN')
      .flush({
        content: [{ questionUuid: 'qu-1', questionText: '<p>Two plus two</p>', mainReason: 'UNCLEAR', reportCount: 3 }],
        totalElements: 1,
      });
    fixture.detectChanges();

    const text = fixture.nativeElement.textContent;
    expect(text).toContain('Two plus two');
    expect(text).toContain('Unclear text');
    expect(text).toContain('Open (1)');
  });
});
