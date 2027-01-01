import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable } from '@angular/core';
import { EMPTY, Observable, expand, map, reduce } from 'rxjs';
import { ApiConfiguration } from '../../learncoreservices/api-configuration';
import { DailyQuizQuestionResponse } from '../../learncoreservices/models/daily-quiz-question-response';
import { DailyQuizResponse } from '../../learncoreservices/models/daily-quiz-response';
import { PageDailyQuizQuestionResponse } from '../../learncoreservices/models/page-daily-quiz-question-response';
import { PageDailyQuizResponse } from '../../learncoreservices/models/page-daily-quiz-response';
import { PageWeeklyQuizQuestionResponse } from '../../learncoreservices/models/page-weekly-quiz-question-response';
import { PageWeeklyQuizResponse } from '../../learncoreservices/models/page-weekly-quiz-response';
import { WeeklyQuizQuestionResponse } from '../../learncoreservices/models/weekly-quiz-question-response';
import { WeeklyQuizResponse } from '../../learncoreservices/models/weekly-quiz-response';

export type QuizKind = 'daily' | 'weekly';

/** A daily quiz (date = its day) or a weekly exam (date = its first day). */
export interface Quiz {
  uuid: string;
  date: string;
}

export type QuizQuestion = DailyQuizQuestionResponse | WeeklyQuizQuestionResponse;

export interface FindQuizzesQuery {
  page: number;
  size: number;
  sortDirection: 'ASC' | 'DESC';
  date?: string;
}

/** The daily and weekly endpoints are the same, apart from their paths and field names. */
const API = {
  daily: {
    quizzes: 'daily-quizzes',
    questions: 'daily-quiz-questions',
    date: 'quizDate',
    quizUuid: 'dailyQuizUuid',
  },
  weekly: {
    quizzes: 'weekly-quizzes',
    questions: 'weekly-quiz-questions',
    date: 'weekStart',
    quizUuid: 'weeklyQuizUuid',
  },
} as const;

/** The API never returns more rows than this per page. */
const MAX_PAGE_SIZE = 100;

@Injectable({ providedIn: 'root' })
export class QuizzesApiService {
  constructor(
    private readonly http: HttpClient,
    private readonly apiConfig: ApiConfiguration
  ) {}

  getQuizzes(
    kind: QuizKind,
    query: FindQuizzesQuery
  ): Observable<{ quizzes: Quiz[]; total: number }> {
    let params = new HttpParams()
      .set('page', query.page)
      .set('size', query.size)
      .set('sortBy', API[kind].date)
      .set('sortDirection', query.sortDirection);
    if (query.date) {
      params = params.set(API[kind].date, query.date);
    }
    return this.http
      .get<PageDailyQuizResponse | PageWeeklyQuizResponse>(this.url(API[kind].quizzes), { params })
      .pipe(
        map((page) => ({
          quizzes: (page.content ?? []).map((quiz) => this.toQuiz(quiz)),
          total: page.totalElements ?? 0,
        }))
      );
  }

  createQuiz(kind: QuizKind, date: string): Observable<Quiz> {
    return this.http
      .post<DailyQuizResponse | WeeklyQuizResponse>(this.url(API[kind].quizzes), {
        [API[kind].date]: date,
      })
      .pipe(map((quiz) => this.toQuiz(quiz)));
  }

  updateQuiz(kind: QuizKind, uuid: string, date: string): Observable<Quiz> {
    return this.http
      .patch<DailyQuizResponse | WeeklyQuizResponse>(this.url(API[kind].quizzes, uuid), {
        [API[kind].date]: date,
      })
      .pipe(map((quiz) => this.toQuiz(quiz)));
  }

  deleteQuiz(kind: QuizKind, uuid: string): Observable<void> {
    return this.http.delete<void>(this.url(API[kind].quizzes, uuid));
  }

  /** Every question of the quiz, in display order. */
  getQuestions(kind: QuizKind, quizUuid: string): Observable<QuizQuestion[]> {
    const getPage = (page: number) =>
      this.http.get<PageDailyQuizQuestionResponse | PageWeeklyQuizQuestionResponse>(
        this.url(API[kind].questions),
        {
          params: new HttpParams()
            .set(API[kind].quizUuid, quizUuid)
            .set('page', page)
            .set('size', MAX_PAGE_SIZE)
            .set('sortBy', 'displayOrder')
            .set('sortDirection', 'ASC'),
        }
      );
    return getPage(0).pipe(
      expand((page) => (page.last === false ? getPage((page.number ?? 0) + 1) : EMPTY)),
      reduce((all, page) => all.concat(page.content ?? []), [] as QuizQuestion[])
    );
  }

  /** Adds the question at the end of the quiz. */
  addQuestion(kind: QuizKind, quizUuid: string, questionUuid: string): Observable<QuizQuestion> {
    return this.http.post<QuizQuestion>(this.url(API[kind].questions), {
      [API[kind].quizUuid]: quizUuid,
      questionUuid,
    });
  }

  moveQuestion(kind: QuizKind, id: number, displayOrder: number): Observable<QuizQuestion> {
    return this.http.patch<QuizQuestion>(this.url(API[kind].questions, id), { displayOrder });
  }

  removeQuestion(kind: QuizKind, id: number): Observable<void> {
    return this.http.delete<void>(this.url(API[kind].questions, id));
  }

  private toQuiz(quiz: DailyQuizResponse & WeeklyQuizResponse): Quiz {
    return { uuid: quiz.uuid ?? '', date: quiz.quizDate ?? quiz.weekStart ?? '' };
  }

  private url(...path: (string | number)[]): string {
    return [this.apiConfig.rootUrl, ...path].join('/');
  }
}
