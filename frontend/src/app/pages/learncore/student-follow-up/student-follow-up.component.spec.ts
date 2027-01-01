import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';

import { StudentFollowUpComponent } from './student-follow-up.component';

describe('StudentFollowUpComponent', () => {
  let fixture: ComponentFixture<StudentFollowUpComponent>;
  let http: HttpTestingController;

  const text = () => {
    fixture.detectChanges();
    return fixture.nativeElement.textContent as string;
  };

  beforeEach(async () => {
    jasmine.clock().install().mockDate(new Date(2027, 2, 29, 0, 30)); // the day after the clocks change
    await TestBed.configureTestingModule({
      imports: [StudentFollowUpComponent],
      providers: [provideHttpClient(), provideHttpClientTesting()],
    }).compileComponents();

    http = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(StudentFollowUpComponent);
    fixture.detectChanges();
  });

  afterEach(() => {
    jasmine.clock().uninstall();
    http.verify();
  });

  it('lists the students, filters them and shows one', () => {
    const list = http.expectOne((request) => request.url.endsWith('/admin/student-follow-up'));
    expect(list.request.params.has('status')).toBeFalse();
    list.flush({
      summary: { INACTIVE: 4, BEHIND: 0, ON_TRACK: 17, NO_GOAL: 3 },
      students: {
        content: [
          { uuid: 'us-1', username: 'Jeanne', email: 'j+1@test.local', status: 'INACTIVE', examDate: '2027-04-10', lastActivityAt: '2027-03-23T23:50:00' },
        ],
        totalElements: 1,
      },
    });
    expect(text()).toContain('12 days');
    expect(text()).toContain('6 days ago');

    const page = fixture.componentInstance;
    expect(page.examLabel({ examDate: '2027-03-28' })).toBe('Passed');
    expect(page.examLabel({ examDate: '2027-03-29' })).toBe('Today');
    expect(page.activityLabel({ lastActivityAt: '2027-03-28T23:59:00' })).toBe('Yesterday');

    page.select(page.rows[0]);
    http.expectOne((request) => request.url.endsWith('/admin/students/us-1/progress')).flush({
      weakestCompetencies: [{ categoryUuid: 'ca-1', categoryName: 'Parité', percentage: 28 }],
    });
    expect(text()).toContain('Parité');
    expect(text()).toContain('No goal set yet.');
    expect(fixture.nativeElement.querySelector('a[href^="mailto:"]').getAttribute('href')).toBe('mailto:j%2B1@test.local');

    page.filter('BEHIND');
    http.expectOne((request) => request.params.get('status') === 'BEHIND').flush({ summary: {}, students: {} });
    expect(text()).toContain('No student in this status.');
    expect(page.selected).toBeNull();
  });
});
