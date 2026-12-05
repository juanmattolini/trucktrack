import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { forkJoin } from 'rxjs';
import * as XLSX from 'xlsx';
import { BreadcrumbComponent } from '../shared/breadcrumb/breadcrumb.component';
import { PassengerBoardingsService } from './passenger-boardings.service';
import { PassengerBoardingEvent } from './passenger-boardings.model';

@Component({
  selector: 'app-passenger-boardings',
  standalone: true,
  imports: [CommonModule, FormsModule, BreadcrumbComponent],
  templateUrl: './passenger-boardings.component.html',
  styleUrl: './passenger-boardings.component.scss',
  changeDetection: ChangeDetectionStrategy.OnPush
})
export class PassengerBoardingsComponent {
  private readonly service = inject(PassengerBoardingsService);
  readonly events = signal<PassengerBoardingEvent[]>([]);
  readonly totalBoardings = signal(0);
  readonly totalElements = signal(0);
  readonly page = signal(0);
  readonly pageSize = 50;
  readonly loading = signal(false);
  readonly error = signal<string | null>(null);

  startDate = '';
  endDate = '';
  truckId = '';

  constructor() {
    this.load();
  }

  load(page = 0): void {
    this.loading.set(true);
    this.error.set(null);
    const filters = this.filters();
    forkJoin({
      page: this.service.getBoardings(filters, page, this.pageSize),
      summary: this.service.getSummary(filters)
    }).subscribe({
      next: result => {
        this.events.set(result.page.content);
        this.totalElements.set(result.page.totalElements);
        this.totalBoardings.set(result.summary.totalBoardings);
        this.page.set(result.page.page);
        this.loading.set(false);
      },
      error: () => {
        this.error.set('No se pudieron cargar los registros de abordaje.');
        this.loading.set(false);
      }
    });
  }

  previousPage(): void {
    if (this.page() > 0) {
      this.load(this.page() - 1);
    }
  }

  nextPage(): void {
    if ((this.page() + 1) * this.pageSize < this.totalElements()) {
      this.load(this.page() + 1);
    }
  }

  exportCurrentPage(): void {
    const rows = this.events().map(event => ({
      'Documento (enmascarado)': event.maskedDocument,
      'Viaje': event.tripId,
      'Vehículo': event.truckId,
      'Conductor': event.driverId,
      'Sector': event.sector,
      'Turno': event.shift,
      'Capturado': new Date(event.capturedAt).toLocaleString(),
      'Método': event.captureMethod === 'SCAN' ? 'Escaneo' : 'Manual',
      'Latitud': event.latitude,
      'Longitud': event.longitude
    }));
    const sheet = XLSX.utils.json_to_sheet(rows);
    const workbook = XLSX.utils.book_new();
    XLSX.utils.book_append_sheet(workbook, sheet, 'Abordajes');
    XLSX.writeFile(workbook, `rutanexo-abordajes-${new Date().toISOString().slice(0, 10)}.xlsx`);
  }

  mapUrl(event: PassengerBoardingEvent): string {
    const coordinates = `${event.latitude},${event.longitude}`;
    return `https://www.openstreetmap.org/?mlat=${event.latitude}&mlon=${event.longitude}#map=16/${coordinates}`;
  }

  private filters(): { startDate?: string; endDate?: string; truckId?: string } {
    return {
      startDate: this.startDate ? `${this.startDate}T00:00:00Z` : undefined,
      endDate: this.endDate ? `${this.endDate}T23:59:59.999Z` : undefined,
      truckId: this.truckId.trim() || undefined
    };
  }
}
