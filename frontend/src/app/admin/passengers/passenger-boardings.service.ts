import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import {
  PassengerBoardingPage,
  PassengerBoardingSummary
} from './passenger-boardings.model';

@Injectable({ providedIn: 'root' })
export class PassengerBoardingsService {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = `${environment.apiUrl}/admin/passengers`;

  getBoardings(
    filters: { startDate?: string; endDate?: string; truckId?: string },
    page: number,
    size: number
  ): Observable<PassengerBoardingPage> {
    let params = new HttpParams().set('page', page).set('size', size);
    if (filters.startDate) {
      params = params.set('startDate', filters.startDate);
    }
    if (filters.endDate) {
      params = params.set('endDate', filters.endDate);
    }
    if (filters.truckId) {
      params = params.set('truckId', filters.truckId);
    }
    return this.http.get<PassengerBoardingPage>(this.baseUrl, { params });
  }

  getSummary(filters: { startDate?: string; endDate?: string; truckId?: string }): Observable<PassengerBoardingSummary> {
    let params = new HttpParams();
    if (filters.startDate) {
      params = params.set('startDate', filters.startDate);
    }
    if (filters.endDate) {
      params = params.set('endDate', filters.endDate);
    }
    if (filters.truckId) {
      params = params.set('truckId', filters.truckId);
    }
    return this.http.get<PassengerBoardingSummary>(`${this.baseUrl}/summary`, { params });
  }
}
