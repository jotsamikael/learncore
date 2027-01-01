import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { ApiConfiguration } from '../../learncoreservices/api-configuration';
import { Row } from '../../learncoreservices/models/row';
import { StudentFollowUpResponse } from '../../learncoreservices/models/student-follow-up-response';
import { StudentProgressResponse } from '../../learncoreservices/models/student-progress-response';

export type FollowUpStatus = NonNullable<Row['status']>;

@Injectable({ providedIn: 'root' })
export class StudentFollowUpApiService {
  constructor(
    private readonly http: HttpClient,
    private readonly apiConfig: ApiConfiguration
  ) {}

  /** The students who need a message first. The totals always count everyone. */
  getFollowUp(
    status: FollowUpStatus | null,
    page: number,
    size: number
  ): Observable<StudentFollowUpResponse> {
    let params = new HttpParams().set('page', page).set('size', size);
    if (status) {
      params = params.set('status', status);
    }
    return this.http.get<StudentFollowUpResponse>(
      `${this.apiConfig.rootUrl}/admin/student-follow-up`,
      { params }
    );
  }

  getProgress(studentUuid: string): Observable<StudentProgressResponse> {
    return this.http.get<StudentProgressResponse>(
      `${this.apiConfig.rootUrl}/admin/students/${studentUuid}/progress`
    );
  }
}
