import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { ApiConfiguration } from '../../learncoreservices/api-configuration';
import { CloseReportsRequest } from '../../learncoreservices/models/close-reports-request';
import { PageReportedQuestionResponse } from '../../learncoreservices/models/page-reported-question-response';

export type ReportStatus = CloseReportsRequest['status'];

@Injectable({ providedIn: 'root' })
export class QuestionReportsApiService {
  constructor(
    private readonly http: HttpClient,
    private readonly apiConfig: ApiConfiguration
  ) {}

  /** The questions having reports in this status, the most reported first. */
  getReportedQuestions(
    status: ReportStatus,
    page: number,
    size: number
  ): Observable<PageReportedQuestionResponse> {
    return this.http.get<PageReportedQuestionResponse>(this.url(), {
      params: new HttpParams().set('status', status).set('page', page).set('size', size),
    });
  }

  /** Closes every open report of the question. */
  closeReports(questionUuid: string, status: 'RESOLVED' | 'REJECTED'): Observable<void> {
    return this.http.patch<void>(`${this.url()}/${questionUuid}`, { status });
  }

  private url(): string {
    return `${this.apiConfig.rootUrl}/admin/question-reports`;
  }
}
