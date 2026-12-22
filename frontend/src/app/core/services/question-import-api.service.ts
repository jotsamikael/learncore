import { HttpClient } from '@angular/common/http';
import { Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { ApiConfiguration } from '../../learncoreservices/api-configuration';
import { QuestionImportResponse } from '../../learncoreservices/models/question-import-response';

@Injectable({ providedIn: 'root' })
export class QuestionImportApiService {

  constructor(
    private readonly http: HttpClient,
    private readonly apiConfig: ApiConfiguration
  ) {}

  importQuestions(file: File): Observable<QuestionImportResponse> {
    const formData = new FormData();
    formData.append('file', file, file.name);
    return this.http.post<QuestionImportResponse>(
      `${this.apiConfig.rootUrl}/questions/import`,
      formData
    );
  }

  downloadTemplate(): Observable<Blob> {
    return this.http.get(`${this.apiConfig.rootUrl}/questions/import/template`, {
      responseType: 'blob',
    });
  }
}
