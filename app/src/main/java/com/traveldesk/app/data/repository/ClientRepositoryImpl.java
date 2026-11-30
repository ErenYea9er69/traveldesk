package com.traveldesk.app.data.repository;

import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Query;
import com.google.firebase.firestore.QuerySnapshot;
import com.google.firebase.firestore.WriteBatch;
import com.traveldesk.app.domain.model.Client;
import com.traveldesk.app.domain.model.ClientWithStats;

import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Implementation of ClientRepository using Cloud Firestore and AuthRepository.
 * Enforces BR-01 agent isolation, CLI-01 through CLI-09 validation and constraints,
 * and atomic cascade deletion (BR-08, CLI-05, T-11).
 */
public class ClientRepositoryImpl implements ClientRepository {

    public static final String COLLECTION_CLIENTS = "clients";
    public static final String COLLECTION_TRIPS = "trips";
    public static final String COLLECTION_PAYMENTS = "payments";
    public static final String COLLECTION_SUGGESTIONS = "aiSuggestions";

    private final FirebaseFirestore firestore;
    private final AuthRepository authRepository;

    /**
     * Default constructor using standard singletons.
     */
    public ClientRepositoryImpl() {
        this(FirebaseFirestore.getInstance(), new AuthRepositoryImpl());
    }

    /**
     * Dependency injection constructor for testing.
     *
     * @param firestore Configured or mocked FirebaseFirestore instance.
     * @param authRepository Configured or mocked AuthRepository instance.
     */
    public ClientRepositoryImpl(FirebaseFirestore firestore, AuthRepository authRepository) {
        this.firestore = firestore;
        this.authRepository = authRepository;
    }

    @Override
    public Task<String> saveClient(Client client) {
        String agentId = authRepository.getCurrentAgentId();
        if (agentId == null) {
            return Tasks.forException(new IllegalStateException("User is not authenticated."));
        }
        String validationError = ClientValidator.validateClient(client);
        if (validationError != null) {
            return Tasks.forException(new IllegalArgumentException(validationError));
        }

        Date now = new Date();
        client.setAgentId(agentId);
        client.setCreatedAt(now);
        client.setUpdatedAt(now);

        DocumentReference docRef;
        if (client.getId() == null || client.getId().trim().isEmpty()) {
            docRef = firestore.collection(COLLECTION_CLIENTS).document();
            client.setId(docRef.getId());
        } else {
            docRef = firestore.collection(COLLECTION_CLIENTS).document(client.getId());
        }

        return docRef.set(client).onSuccessTask(aVoid -> Tasks.forResult(client.getId()));
    }

    @Override
    public Task<Void> updateClient(Client client) {
        String agentId = authRepository.getCurrentAgentId();
        if (agentId == null) {
            return Tasks.forException(new IllegalStateException("User is not authenticated."));
        }
        if (client == null || client.getId() == null || client.getId().trim().isEmpty()) {
            return Tasks.forException(new IllegalArgumentException("Client ID is required for update."));
        }
        String validationError = ClientValidator.validateClient(client);
        if (validationError != null) {
            return Tasks.forException(new IllegalArgumentException(validationError));
        }

        client.setAgentId(agentId);
        client.setUpdatedAt(new Date());

        return firestore.collection(COLLECTION_CLIENTS).document(client.getId()).set(client);
    }

    @Override
    public Task<Client> getClientById(String clientId) {
        String agentId = authRepository.getCurrentAgentId();
        if (agentId == null) {
            return Tasks.forException(new IllegalStateException("User is not authenticated."));
        }
        if (clientId == null || clientId.trim().isEmpty()) {
            return Tasks.forException(new IllegalArgumentException("Client ID cannot be null or empty."));
        }

        return firestore.collection(COLLECTION_CLIENTS).document(clientId).get()
                .onSuccessTask(snapshot -> {
                    if (snapshot == null || !snapshot.exists()) {
                        return Tasks.forResult(null);
                    }
                    Client client = snapshot.toObject(Client.class);
                    if (client != null) {
                        if (client.getId() == null) {
                            client.setId(snapshot.getId());
                        }
                        // Enforce BR-01 agent isolation
                        if (!agentId.equals(client.getAgentId())) {
                            return Tasks.forResult(null);
                        }
                    }
                    return Tasks.forResult(client);
                });
    }

    @Override
    public Task<List<Client>> getClients() {
        String agentId = authRepository.getCurrentAgentId();
        if (agentId == null) {
            return Tasks.forException(new IllegalStateException("User is not authenticated."));
        }

        return firestore.collection(COLLECTION_CLIENTS)
                .whereEqualTo("agentId", agentId)
                .orderBy("fullName", Query.Direction.ASCENDING)
                .get()
                .onSuccessTask(querySnapshot -> Tasks.forResult(mapClientsSnapshot(querySnapshot)));
    }

    @Override
    public Task<List<Client>> getClientsUnorderedFallback() {
        String agentId = authRepository.getCurrentAgentId();
        if (agentId == null) {
            return Tasks.forException(new IllegalStateException("User is not authenticated."));
        }

        return firestore.collection(COLLECTION_CLIENTS)
                .whereEqualTo("agentId", agentId)
                .get()
                .onSuccessTask(querySnapshot -> {
                    List<Client> clients = mapClientsSnapshot(querySnapshot);
                    clients.sort((a, b) -> {
                        String nameA = a.getFullName() != null ? a.getFullName() : "";
                        String nameB = b.getFullName() != null ? b.getFullName() : "";
                        return nameA.compareToIgnoreCase(nameB);
                    });
                    return Tasks.forResult(clients);
                });
    }

    private List<Client> mapClientsSnapshot(QuerySnapshot querySnapshot) {
        List<Client> clients = new ArrayList<>();
        if (querySnapshot != null) {
            for (DocumentSnapshot doc : querySnapshot.getDocuments()) {
                Client client = doc.toObject(Client.class);
                if (client != null) {
                    if (client.getId() == null) {
                        client.setId(doc.getId());
                    }
                    clients.add(client);
                }
            }
        }
        return clients;
    }

    @Override
    public Task<List<ClientWithStats>> getClientsWithStats() {
        String agentId = authRepository.getCurrentAgentId();
        if (agentId == null) {
            return Tasks.forException(new IllegalStateException("User is not authenticated."));
        }

        return getClients().continueWithTask(clientsTask -> {
            if (clientsTask.isSuccessful()) {
                return combineClientsWithTripsTask(agentId, clientsTask.getResult());
            }
            return getClientsUnorderedFallback().onSuccessTask(clients ->
                    combineClientsWithTripsTask(agentId, clients));
        });
    }

    private Task<List<ClientWithStats>> combineClientsWithTripsTask(String agentId, List<Client> clients) {
        return firestore.collection(COLLECTION_TRIPS)
                .whereEqualTo("agentId", agentId)
                .get()
                .onSuccessTask(tripsSnapshot -> {
                    List<ClientWithStats> stats = combineClientsWithTripCounts(clients, tripsSnapshot);
                    return Tasks.forResult(stats);
                });
    }

    @Override
    public Task<Void> deleteClientCascade(String clientId) {
        String agentId = authRepository.getCurrentAgentId();
        if (agentId == null) {
            return Tasks.forException(new IllegalStateException("User is not authenticated."));
        }
        if (clientId == null || clientId.trim().isEmpty()) {
            return Tasks.forException(new IllegalArgumentException("Client ID cannot be null or empty."));
        }

        Task<QuerySnapshot> tripsQuery = firestore.collection(COLLECTION_TRIPS)
                .whereEqualTo("agentId", agentId)
                .whereEqualTo("clientId", clientId)
                .get();

        Task<QuerySnapshot> paymentsQuery = firestore.collection(COLLECTION_PAYMENTS)
                .whereEqualTo("agentId", agentId)
                .whereEqualTo("clientId", clientId)
                .get();

        Task<QuerySnapshot> suggestionsQuery = firestore.collection(COLLECTION_SUGGESTIONS)
                .whereEqualTo("agentId", agentId)
                .whereEqualTo("clientId", clientId)
                .get();

        return tripsQuery.onSuccessTask(tripsSnapshot ->
                paymentsQuery.onSuccessTask(paymentsSnapshot ->
                        suggestionsQuery.onSuccessTask(suggestionsSnapshot -> {
                            WriteBatch batch = firestore.batch();
                            populateCascadeBatch(batch, clientId, tripsSnapshot, paymentsSnapshot, suggestionsSnapshot);
                            return batch.commit();
                        })
                )
        );
    }

    @Override
    public List<Client> filterClients(List<Client> clients, String query) {
        if (clients == null) {
            return new ArrayList<>();
        }
        if (query == null || query.trim().isEmpty()) {
            return new ArrayList<>(clients);
        }

        String trimmedQuery = query.trim();
        String lowerQuery = trimmedQuery.toLowerCase(Locale.ROOT);
        String sanitizedQueryPhone = sanitizePhone(trimmedQuery);

        List<Client> filtered = new ArrayList<>();
        for (Client client : clients) {
            if (client == null) {
                continue;
            }
            boolean matchName = client.getFullName() != null &&
                    client.getFullName().toLowerCase(Locale.ROOT).contains(lowerQuery);

            boolean matchPhone = false;
            if (!sanitizedQueryPhone.isEmpty() && client.getPhone() != null) {
                String clientPhoneSanitized = sanitizePhone(client.getPhone());
                matchPhone = clientPhoneSanitized.contains(sanitizedQueryPhone);
            }

            if (matchName || matchPhone) {
                filtered.add(client);
            }
        }
        return filtered;
    }

    /**
     * Helper to populate a WriteBatch with all child records and client document to delete.
     */
    public void populateCascadeBatch(WriteBatch batch, String clientId,
                                     QuerySnapshot trips, QuerySnapshot payments, QuerySnapshot suggestions) {
        // 1. Delete client document
        DocumentReference clientRef = firestore.collection(COLLECTION_CLIENTS).document(clientId);
        batch.delete(clientRef);

        // 2. Delete child trips
        if (trips != null) {
            for (DocumentSnapshot doc : trips.getDocuments()) {
                batch.delete(doc.getReference());
            }
        }

        // 3. Delete child payments
        if (payments != null) {
            for (DocumentSnapshot doc : payments.getDocuments()) {
                batch.delete(doc.getReference());
            }
        }

        // 4. Delete child AI suggestions
        if (suggestions != null) {
            for (DocumentSnapshot doc : suggestions.getDocuments()) {
                batch.delete(doc.getReference());
            }
        }
    }

    /**
     * Helper to combine clients list with trips count map.
     * Package-private for isolated unit testing.
     */
    List<ClientWithStats> combineClientsWithTripCounts(List<Client> clients, QuerySnapshot tripsSnapshot) {
        Map<String, Integer> tripCountMap = new HashMap<>();
        if (tripsSnapshot != null) {
            for (DocumentSnapshot tripDoc : tripsSnapshot.getDocuments()) {
                java.util.LinkedHashSet<String> participants = new java.util.LinkedHashSet<>();
                Object rawList = tripDoc.get("participantIds");
                if (rawList instanceof List<?>) {
                    for (Object obj : (List<?>) rawList) {
                        if (obj != null && !obj.toString().trim().isEmpty()) {
                            participants.add(obj.toString().trim());
                        }
                    }
                }
                if (participants.isEmpty()) {
                    String clientId = tripDoc.getString("clientId");
                    if (clientId != null && !clientId.isEmpty()) {
                        participants.add(clientId);
                    }
                }
                for (String cid : participants) {
                    tripCountMap.put(cid, tripCountMap.getOrDefault(cid, 0) + 1);
                }
            }
        }

        List<ClientWithStats> statsList = new ArrayList<>(clients != null ? clients.size() : 0);
        if (clients != null) {
            for (Client client : clients) {
                int count = tripCountMap.getOrDefault(client.getId(), 0);
                statsList.add(new ClientWithStats(client, count));
            }
        }
        return statsList;
    }

    /**
     * Sanitizes a phone string by stripping non-digit and non-plus characters.
     */
    private static String sanitizePhone(String phone) {
        if (phone == null) {
            return "";
        }
        return phone.replaceAll("[^0-9+]", "");
    }
}
