import React, { useCallback, useEffect, useRef, useState } from 'react';
import {
  ActivityIndicator,
  Alert,
  ScrollView,
  StyleSheet,
  Text,
  TextInput,
  TouchableOpacity,
  View,
} from 'react-native';
import { SafeAreaView } from 'react-native-safe-area-context';
import { CameraView, useCameraPermissions } from 'expo-camera';
import * as Location from 'expo-location';
import NetInfo from '@react-native-community/netinfo';
import { Ionicons } from '@expo/vector-icons';
import { RouteProp, useNavigation, useRoute } from '@react-navigation/native';
import type { NativeStackNavigationProp } from '@react-navigation/native-stack';
import {
  PassengerBoardingEvent,
  PassengerBoardingPage,
  PassengerBoardingService,
  PassengerBoardingRequest,
  Trip,
  TripService,
} from '../services/api';
import {
  cachePassengerBoardings,
  cacheTrip,
  getPendingPassengerBoardings,
  getCachedPassengerBoardings,
  getCachedTrips,
  isOnline,
  PendingPassengerBoarding,
  removePendingPassengerBoarding,
  savePendingPassengerBoarding,
} from '../services/offlineStorage';
import { useAuthStore } from '../store/authStore';

type PassengerControlStack = {
  PassengerControl: { tripId: string };
};

type PassengerControlRoute = RouteProp<PassengerControlStack, 'PassengerControl'>;

function createUuid(): string {
  return 'xxxxxxxx-xxxx-4xxx-yxxx-xxxxxxxxxxxx'.replace(/[xy]/g, character => {
    const random = Math.floor(Math.random() * 16);
    return (character === 'x' ? random : (random & 0x3) | 0x8).toString(16);
  });
}

export default function PassengerControlScreen() {
  const navigation = useNavigation<NativeStackNavigationProp<PassengerControlStack>>();
  const { tripId } = useRoute<PassengerControlRoute>().params;
  const currentUser = useAuthStore(state => state.user);
  const [permission, requestPermission] = useCameraPermissions();
  const [document, setDocument] = useState('');
  const [sector, setSector] = useState('');
  const [shift, setShift] = useState('');
  const [cameraOpen, setCameraOpen] = useState(false);
  const [online, setOnline] = useState(false);
  const [loading, setLoading] = useState(true);
  const [saving, setSaving] = useState(false);
  const [events, setEvents] = useState<PassengerBoardingEvent[]>([]);
  const [totalEvents, setTotalEvents] = useState(0);
  const [trip, setTrip] = useState<Trip | null>(null);
  const [pending, setPending] = useState<PendingPassengerBoarding[]>([]);
  const [pendingDocuments, setPendingDocuments] = useState<Record<string, string>>({});
  const [captureMethod, setCaptureMethod] = useState<'SCAN' | 'MANUAL'>('MANUAL');
  const scanHandled = useRef(false);

  const refresh = useCallback(async () => {
    const queued = await getPendingPassengerBoardings();
    setPending(queued.filter(item => item.tripId === tripId && item.driverId === currentUser?.id));
    const connected = await isOnline();
    setOnline(connected);
    if (connected) {
      const [page, tripDetails]: [PassengerBoardingPage, Trip] = await Promise.all([
        PassengerBoardingService.getForTrip(tripId),
        TripService.getTripById(tripId),
      ]);
      setEvents(page.content);
      setTotalEvents(page.totalElements);
      setTrip(tripDetails);
      if (currentUser?.id) {
        await cachePassengerBoardings(currentUser.id, tripId, page.content, page.totalElements);
        await cacheTrip(currentUser.id, tripDetails);
      }
      if (tripDetails.sector) setSector(current => current || tripDetails.sector || '');
      if (tripDetails.shift) setShift(current => current || tripDetails.shift || '');
    } else {
      if (!currentUser?.id) throw new Error('No se pudo identificar la sesión del conductor.');
      const [cachedTrip, cachedBoardings] = await Promise.all([
        getCachedTrips(currentUser.id).then(trips => trips.find(item => item.id === tripId)),
        getCachedPassengerBoardings(currentUser.id, tripId),
      ]);
      if (!cachedTrip) throw new Error('Este viaje no está guardado para uso sin conexión.');
      setTrip(cachedTrip);
      setEvents(cachedBoardings.events);
      setTotalEvents(cachedBoardings.totalElements);
      if (cachedTrip.sector) setSector(current => current || cachedTrip.sector || '');
      if (cachedTrip.shift) setShift(current => current || cachedTrip.shift || '');
    }
    setLoading(false);
  }, [currentUser?.id, tripId]);

  useEffect(() => {
    const unsubscribe = NetInfo.addEventListener(state => {
      setOnline(state.isConnected === true && state.isInternetReachable !== false);
    });
    refresh().catch(error => {
      console.error('Unable to load passenger boarding events:', error);
      Alert.alert('Error', 'No se pudieron cargar los abordajes de este viaje.');
      setLoading(false);
    });
    return unsubscribe;
  }, [refresh]);

  const getLocation = async () => {
    const locationPermission = await Location.requestForegroundPermissionsAsync();
    if (!locationPermission.granted) {
      throw new Error('Se necesita permiso de ubicación para registrar el abordaje.');
    }
    const location = await Location.getCurrentPositionAsync({ accuracy: Location.Accuracy.Balanced });
    return {
      latitude: location.coords.latitude,
      longitude: location.coords.longitude,
    };
  };

  const handleBoarding = async () => {
    const passengerDocument = document.trim();
    const normalizedDocument = passengerDocument.replace(/[^A-Za-z0-9]/g, '');
    if (normalizedDocument.length < 6 || normalizedDocument.length > 32) {
      Alert.alert('Documento inválido', 'Ingresá un documento de entre 6 y 32 letras o números.');
      return;
    }
    if (!sector.trim() || !shift.trim()) {
      Alert.alert('Datos incompletos', 'Indicá el sector y el turno antes de registrar un abordaje.');
      return;
    }

    setSaving(true);
    try {
      const connected = await isOnline();
      setOnline(connected);
      const location = await getLocation();
      const boarding: PassengerBoardingRequest = {
        clientEventId: createUuid(),
        passengerDocument,
        sector: sector.trim(),
        shift: shift.trim(),
        ...location,
        capturedAt: new Date().toISOString(),
        captureMethod,
      };

      if (connected) {
        await PassengerBoardingService.register(tripId, boarding);
        Alert.alert('Abordaje registrado', 'El pasajero quedó asociado al viaje.');
      } else {
        if (!currentUser?.id) throw new Error('No se pudo identificar la sesión del conductor.');
        await savePendingPassengerBoarding({
          clientEventId: boarding.clientEventId,
          tripId,
          driverId: currentUser.id,
          sector: boarding.sector,
          shift: boarding.shift,
          latitude: boarding.latitude,
          longitude: boarding.longitude,
          capturedAt: boarding.capturedAt,
          captureMethod: boarding.captureMethod,
        });
        Alert.alert(
          'Guardado sin conexión',
          'Se guardó el evento sin el DNI. Al recuperar conexión deberás ingresarlo para sincronizar.'
        );
      }

      setDocument('');
      setCameraOpen(false);
      await refresh();
    } catch (error) {
      const message = error instanceof Error ? error.message : 'No se pudo registrar el abordaje.';
      Alert.alert('No se pudo registrar', message);
    } finally {
      setSaving(false);
    }
  };

  const handleScan = async (data: string) => {
    if (scanHandled.current) return;
    scanHandled.current = true;
    setDocument(data.trim());
    setCaptureMethod('SCAN');
    setCameraOpen(false);
  };

  const openScanner = async () => {
    if (!permission?.granted) {
      const result = await requestPermission();
      if (!result.granted) {
        Alert.alert('Permiso requerido', 'Habilitá la cámara para escanear documentos.');
        return;
      }
    }
    scanHandled.current = false;
    setCameraOpen(true);
  };

  const syncPending = async (item: PendingPassengerBoarding) => {
    const passengerDocument = pendingDocuments[item.clientEventId]?.trim() ?? '';
    const normalizedDocument = passengerDocument.replace(/[^A-Za-z0-9]/g, '');
    if (normalizedDocument.length < 6 || normalizedDocument.length > 32) {
      Alert.alert('Documento requerido', 'Ingresá el documento para completar la sincronización.');
      return;
    }

    setSaving(true);
    try {
      await PassengerBoardingService.register(item.tripId, {
        clientEventId: item.clientEventId,
        passengerDocument,
        sector: item.sector,
        shift: item.shift,
        latitude: item.latitude,
        longitude: item.longitude,
        capturedAt: item.capturedAt,
        captureMethod: item.captureMethod,
      });
      await removePendingPassengerBoarding(item.clientEventId);
      setPendingDocuments(current => {
        const next = { ...current };
        delete next[item.clientEventId];
        return next;
      });
      await refresh();
    } catch (error) {
      const message = error instanceof Error ? error.message : 'No se pudo sincronizar el abordaje.';
      Alert.alert('Sincronización pendiente', message);
    } finally {
      setSaving(false);
    }
  };

  const totalCount = totalEvents + pending.length;

  if (loading) {
    return (
      <SafeAreaView style={styles.container}>
        <View style={styles.center}>
          <ActivityIndicator size="large" color="#0f766e" />
          <Text style={styles.muted}>Cargando abordajes...</Text>
        </View>
      </SafeAreaView>
    );
  }

  return (
    <SafeAreaView style={styles.container}>
      <ScrollView contentContainerStyle={styles.content}>
        <View style={styles.header}>
          <TouchableOpacity onPress={() => navigation.goBack()} accessibilityLabel="Volver">
            <Ionicons name="arrow-back" size={24} color="#0f172a" />
          </TouchableOpacity>
          <View style={styles.headerText}>
            <Text style={styles.title}>Control de pasajeros</Text>
            <Text style={styles.muted}>{trip?.destination || `Viaje ${tripId.slice(0, 8)}`}</Text>
          </View>
          <View style={[styles.connectionDot, { backgroundColor: online ? '#16a34a' : '#f59e0b' }]} />
          <Text style={styles.connectionText}>{online ? 'En línea' : 'Sin conexión'}</Text>
        </View>

        <View style={styles.countCard}>
          <Text style={styles.countLabel}>Pasajeros registrados</Text>
          <Text style={styles.count}>{totalCount}</Text>
          <Text style={styles.muted}>
            {pending.length > 0 ? `${pending.length} evento(s) esperando documento y sincronización` : 'Sin pendientes de sincronización'}
          </Text>
        </View>

        <View style={styles.card}>
          <Text style={styles.sectionTitle}>Nuevo abordaje</Text>
          <TextInput
            style={styles.input}
            placeholder="Sector"
            value={trip?.sector || sector}
            onChangeText={setSector}
            autoCapitalize="words"
            accessibilityLabel="Sector"
            editable={!trip?.sector}
          />
          <TextInput
            style={styles.input}
            placeholder="Turno (por ejemplo, mañana)"
            value={trip?.shift || shift}
            onChangeText={setShift}
            autoCapitalize="sentences"
            accessibilityLabel="Turno"
            editable={!trip?.shift}
          />

          {cameraOpen ? (
            <View style={styles.cameraContainer}>
              <CameraView
                style={styles.camera}
                facing="back"
                barcodeScannerSettings={{ barcodeTypes: ['pdf417', 'qr', 'code128'] }}
                onBarcodeScanned={scanHandled.current ? undefined : result => handleScan(result.data)}
              />
              <TouchableOpacity style={styles.secondaryButton} onPress={() => setCameraOpen(false)}>
                <Text style={styles.secondaryButtonText}>Cerrar cámara</Text>
              </TouchableOpacity>
            </View>
          ) : (
            <TouchableOpacity style={styles.secondaryButton} onPress={openScanner}>
              <Ionicons name="scan-outline" size={19} color="#0f766e" />
              <Text style={styles.secondaryButtonText}>Escanear documento</Text>
            </TouchableOpacity>
          )}

          <TextInput
            style={styles.input}
            placeholder="DNI o documento"
            value={document}
            onChangeText={value => {
              setDocument(value);
              setCaptureMethod('MANUAL');
            }}
            autoCapitalize="characters"
            autoCorrect={false}
            accessibilityLabel="DNI o documento"
          />
          <TouchableOpacity style={styles.primaryButton} onPress={handleBoarding} disabled={saving}>
            {saving ? <ActivityIndicator color="#fff" /> : <Text style={styles.primaryButtonText}>Registrar pasajero</Text>}
          </TouchableOpacity>
          {!online && (
            <Text style={styles.notice}>
              Offline: el evento se guardará sin documento. No se conserva el DNI en el teléfono.
            </Text>
          )}
        </View>

        {pending.length > 0 && (
          <View style={styles.card}>
            <Text style={styles.sectionTitle}>Pendientes de completar</Text>
            {pending.map(item => (
              <View key={item.clientEventId} style={styles.pendingRow}>
                <Text style={styles.pendingTitle}>{item.sector} · {new Date(item.capturedAt).toLocaleString()}</Text>
                <TextInput
                  style={styles.input}
                  placeholder="Ingresá el DNI para sincronizar"
                  value={pendingDocuments[item.clientEventId] ?? ''}
                  onChangeText={value => setPendingDocuments(current => ({
                    ...current,
                    [item.clientEventId]: value,
                  }))}
                  autoCapitalize="characters"
                  autoCorrect={false}
                />
                <TouchableOpacity style={styles.secondaryButton} onPress={() => syncPending(item)} disabled={!online || saving}>
                  <Text style={styles.secondaryButtonText}>{online ? 'Completar y sincronizar' : 'Esperando conexión'}</Text>
                </TouchableOpacity>
              </View>
            ))}
          </View>
        )}

        <View style={styles.card}>
          <Text style={styles.sectionTitle}>Últimos abordajes</Text>
          {events.slice(0, 20).map(event => (
            <View key={event.id} style={styles.eventRow}>
              <View style={styles.eventIcon}>
                <Ionicons name="person-outline" size={18} color="#0f766e" />
              </View>
              <View style={styles.eventDetails}>
                <Text style={styles.eventDocument}>{event.maskedDocument}</Text>
                <Text style={styles.muted}>{event.sector} · {event.shift} · {new Date(event.capturedAt).toLocaleTimeString()}</Text>
                <Text style={styles.coordinates}>{event.latitude.toFixed(5)}, {event.longitude.toFixed(5)}</Text>
              </View>
              <Text style={styles.method}>{event.captureMethod === 'SCAN' ? 'Escaneo' : 'Manual'}</Text>
            </View>
          ))}
          {events.length === 0 && <Text style={styles.muted}>Todavía no hay pasajeros sincronizados para este viaje.</Text>}
        </View>
      </ScrollView>
    </SafeAreaView>
  );
}

const styles = StyleSheet.create({
  container: { flex: 1, backgroundColor: '#f1f5f9' },
  content: { padding: 18, gap: 14 },
  center: { flex: 1, justifyContent: 'center', alignItems: 'center', gap: 10 },
  header: { flexDirection: 'row', alignItems: 'center', gap: 12, paddingVertical: 8 },
  headerText: { flex: 1 },
  title: { color: '#0f172a', fontSize: 21, fontWeight: '700' },
  muted: { color: '#64748b', fontSize: 13, marginTop: 4 },
  connectionDot: { width: 9, height: 9, borderRadius: 5 },
  connectionText: { color: '#475569', fontSize: 12 },
  countCard: { backgroundColor: '#0f766e', borderRadius: 16, padding: 20 },
  countLabel: { color: '#ccfbf1', fontSize: 14, fontWeight: '600' },
  count: { color: '#fff', fontSize: 40, fontWeight: '800', marginTop: 4 },
  card: { backgroundColor: '#fff', borderRadius: 16, padding: 16, gap: 12 },
  sectionTitle: { color: '#0f172a', fontSize: 16, fontWeight: '700' },
  input: { borderWidth: 1, borderColor: '#cbd5e1', borderRadius: 10, paddingHorizontal: 13, paddingVertical: 11, color: '#0f172a' },
  primaryButton: { backgroundColor: '#0f766e', borderRadius: 10, minHeight: 46, justifyContent: 'center', alignItems: 'center' },
  primaryButtonText: { color: '#fff', fontWeight: '700', fontSize: 15 },
  secondaryButton: { minHeight: 42, borderRadius: 10, borderWidth: 1, borderColor: '#99f6e4', paddingHorizontal: 13, flexDirection: 'row', justifyContent: 'center', alignItems: 'center', gap: 8 },
  secondaryButtonText: { color: '#0f766e', fontWeight: '700' },
  notice: { color: '#92400e', backgroundColor: '#fffbeb', borderRadius: 8, padding: 10, lineHeight: 18 },
  cameraContainer: { overflow: 'hidden', borderRadius: 12, gap: 8 },
  camera: { height: 230, width: '100%' },
  pendingRow: { paddingVertical: 10, borderTopWidth: 1, borderTopColor: '#e2e8f0', gap: 10 },
  pendingTitle: { color: '#334155', fontWeight: '600' },
  eventRow: { flexDirection: 'row', alignItems: 'center', gap: 10, paddingVertical: 10, borderTopWidth: 1, borderTopColor: '#f1f5f9' },
  eventIcon: { width: 36, height: 36, borderRadius: 18, backgroundColor: '#ccfbf1', justifyContent: 'center', alignItems: 'center' },
  eventDetails: { flex: 1 },
  eventDocument: { color: '#0f172a', fontWeight: '700' },
  coordinates: { color: '#64748b', fontSize: 11, marginTop: 2 },
  method: { color: '#64748b', fontSize: 11 },
});
