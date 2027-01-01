import { HttpClient } from '@angular/common/http';
import { Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { ApiConfiguration } from '../../learncoreservices/api-configuration';
import { AdminMiniGameResponse } from '../../learncoreservices/models/admin-mini-game-response';
import { CreateMiniGameRequest } from '../../learncoreservices/models/create-mini-game-request';
import { UpdateMiniGameRequest } from '../../learncoreservices/models/update-mini-game-request';

@Injectable({ providedIn: 'root' })
export class MiniGamesApiService {
  constructor(
    private readonly http: HttpClient,
    private readonly apiConfig: ApiConfiguration
  ) {}

  /** Every game of the tenant, in display order. */
  getGames(): Observable<AdminMiniGameResponse[]> {
    return this.http.get<AdminMiniGameResponse[]>(this.url());
  }

  createGame(body: CreateMiniGameRequest): Observable<AdminMiniGameResponse> {
    return this.http.post<AdminMiniGameResponse>(this.url(), body);
  }

  updateGame(uuid: string, body: UpdateMiniGameRequest): Observable<AdminMiniGameResponse> {
    return this.http.patch<AdminMiniGameResponse>(`${this.url()}/${uuid}`, body);
  }

  deleteGame(uuid: string): Observable<void> {
    return this.http.delete<void>(`${this.url()}/${uuid}`);
  }

  private url(): string {
    return `${this.apiConfig.rootUrl}/admin/mini-games`;
  }
}
