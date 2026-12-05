export interface PassengerBoardingEvent {
  id: string;
  tripId: string;
  driverId: string;
  truckId: string;
  maskedDocument: string;
  sector: string;
  shift: string;
  latitude: number;
  longitude: number;
  captureMethod: 'SCAN' | 'MANUAL';
  capturedAt: string;
}

export interface PassengerBoardingPage {
  content: PassengerBoardingEvent[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
}

export interface PassengerBoardingSummary {
  totalBoardings: number;
}
