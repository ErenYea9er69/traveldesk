package com.traveldesk.app.data.firestore;

import org.junit.BeforeClass;
import org.junit.Test;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.Assert.*;

/**
 * Validates the structure, syntax invariants, security constraints, and emulator
 * configuration of Firestore security rules, composite indexes, and firebase.json.
 */
public class FirestoreRulesStructureTest {

    private static String firestoreRules;
    private static String firestoreIndexes;
    private static String firebaseJson;

    @BeforeClass
    public static void setUp() throws IOException {
        firestoreRules = readFile("firestore.rules");
        firestoreIndexes = readFile("firestore.indexes.json");
        firebaseJson = readFile("firebase.json");
    }

    private static File findFile(String filename) {
        File direct = new File(filename);
        if (direct.exists()) {
            return direct;
        }
        File parentDir = new File("..", filename);
        if (parentDir.exists()) {
            return parentDir;
        }
        File current = new File(".").getAbsoluteFile();
        while (current != null) {
            File candidate = new File(current, filename);
            if (candidate.exists()) {
                return candidate;
            }
            current = current.getParentFile();
        }
        fail("Required configuration file not found in project hierarchy: " + filename);
        return null;
    }

    private static String readFile(String filename) throws IOException {
        File file = findFile(filename);
        assertNotNull("File must not be null: " + filename, file);
        assertTrue("File must exist: " + file.getAbsolutePath(), file.exists());
        return new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8);
    }

    @Test
    public void testRulesVersionIsV2() {
        assertTrue("firestore.rules must specify rules_version = '2';",
                firestoreRules.contains("rules_version = '2';") || firestoreRules.contains("rules_version = \"2\";"));
    }

    @Test
    public void testCloudFirestoreServiceAndDocumentRoot() {
        assertTrue("Must declare service cloud.firestore", firestoreRules.contains("service cloud.firestore"));
        assertTrue("Must match document root", firestoreRules.contains("match /databases/{database}/documents"));
    }

    @Test
    public void testRequiredMatchBlocksPresent() {
        assertTrue("Must define rules for clients collection",
                firestoreRules.contains("match /clients/{clientId}"));
        assertTrue("Must define rules for trips collection",
                firestoreRules.contains("match /trips/{tripId}"));
        assertTrue("Must define rules for payments collection",
                firestoreRules.contains("match /payments/{paymentId}"));
        assertTrue("Must define rules for aiSuggestions collection",
                firestoreRules.contains("match /aiSuggestions/{suggestionId}"));
    }

    @Test
    public void testAgentIdOwnershipFunctionDefined() {
        assertTrue("Must define isAuthenticated helper",
                firestoreRules.contains("function isAuthenticated()"));
        assertTrue("Must check request.auth != null in isAuthenticated",
                firestoreRules.contains("request.auth != null"));
        assertTrue("Must define isOwner helper",
                firestoreRules.contains("function isOwner(agentId)"));
        assertTrue("Must verify request.auth.uid == agentId in isOwner",
                firestoreRules.contains("request.auth.uid == agentId"));
    }

    @Test
    public void testAgentIdOwnershipEnforcedInAllCollections() {
        String clientsBlock = extractMatchBlock(firestoreRules, "clients");
        String tripsBlock = extractMatchBlock(firestoreRules, "trips");
        String paymentsBlock = extractMatchBlock(firestoreRules, "payments");
        String aiSuggestionsBlock = extractMatchBlock(firestoreRules, "aiSuggestions");

        assertMatchBlockEnforcesAgentOwnership("clients", clientsBlock);
        assertMatchBlockEnforcesAgentOwnership("trips", tripsBlock);
        assertMatchBlockEnforcesAgentOwnership("payments", paymentsBlock);
        assertMatchBlockEnforcesAgentOwnership("aiSuggestions", aiSuggestionsBlock);
    }

    @Test
    public void testAgentIdImmutabilityEnforcedOnUpdates() {
        assertTrue("Must define agentId immutability helper or check",
                firestoreRules.contains("agentIdUnchanged()") ||
                        firestoreRules.contains("request.resource.data.agentId == resource.data.agentId"));

        String clientsBlock = extractMatchBlock(firestoreRules, "clients");
        String tripsBlock = extractMatchBlock(firestoreRules, "trips");
        String paymentsBlock = extractMatchBlock(firestoreRules, "payments");
        String aiSuggestionsBlock = extractMatchBlock(firestoreRules, "aiSuggestions");

        assertUpdateEnforcesAgentImmutability("clients", clientsBlock);
        assertUpdateEnforcesAgentImmutability("trips", tripsBlock);
        assertUpdateEnforcesAgentImmutability("payments", paymentsBlock);
        assertUpdateEnforcesAgentImmutability("aiSuggestions", aiSuggestionsBlock);
    }

    @Test
    public void testTripsSecurityConstraints() {
        String tripsBlock = extractMatchBlock(firestoreRules, "trips");

        // Status whitelist
        assertTrue("Trips must whitelist status 'pending'", tripsBlock.contains("'pending'"));
        assertTrue("Trips must whitelist status 'confirmed'", tripsBlock.contains("'confirmed'"));
        assertTrue("Trips must whitelist status 'completed'", tripsBlock.contains("'completed'"));
        assertTrue("Trips must check status in list", tripsBlock.contains("status in ['pending', 'confirmed', 'completed']"));

        // Total price positive
        assertTrue("Trips must require totalPrice > 0", tripsBlock.contains("totalPrice > 0"));
    }

    @Test
    public void testPaymentsSecurityConstraints() {
        String paymentsBlock = extractMatchBlock(firestoreRules, "payments");

        // Positive amount
        assertTrue("Payments must require amount > 0", paymentsBlock.contains("amount > 0"));

        // Method whitelist
        assertTrue("Payments must whitelist method 'cash'", paymentsBlock.contains("'cash'"));
        assertTrue("Payments must whitelist method 'card'", paymentsBlock.contains("'card'"));
        assertTrue("Payments must whitelist method 'transfer'", paymentsBlock.contains("'transfer'"));
        assertTrue("Payments must check method in whitelist", paymentsBlock.contains("method in ['cash', 'card', 'transfer']"));

        // Cross-document parent trip ownership check
        assertTrue("Payments must check parent trip ownership using get(...)",
                paymentsBlock.contains("get(/databases/$(database)/documents/trips/$(request.resource.data.tripId)).data.agentId == request.auth.uid"));
    }

    @Test
    public void testFirestoreIndexesStructure() {
        assertNotNull("firestore.indexes.json must not be null", firestoreIndexes);
        assertTrue("Indexes file must define indexes array", firestoreIndexes.contains("\"indexes\""));

        // Trips index
        assertTrue("Must index trips collection", firestoreIndexes.contains("\"collectionGroup\": \"trips\""));
        assertTrue("Trips index must include agentId field", firestoreIndexes.contains("\"fieldPath\": \"agentId\""));
        assertTrue("Trips index must include departureDate field", firestoreIndexes.contains("\"fieldPath\": \"departureDate\""));

        // Payments index
        assertTrue("Must index payments collection", firestoreIndexes.contains("\"collectionGroup\": \"payments\""));
        assertTrue("Payments index must include agentId field", firestoreIndexes.contains("\"fieldPath\": \"agentId\""));
        assertTrue("Payments index must include date field", firestoreIndexes.contains("\"fieldPath\": \"date\""));
        assertTrue("Payments index must specify DESCENDING order", firestoreIndexes.contains("\"order\": \"DESCENDING\""));
        assertTrue("Indexes must specify ASCENDING order", firestoreIndexes.contains("\"order\": \"ASCENDING\""));
    }

    @Test
    public void testFirebaseJsonStructure() {
        assertNotNull("firebase.json must not be null", firebaseJson);

        // Firestore configuration paths
        assertTrue("firebase.json must specify firestore rules", firebaseJson.contains("\"rules\": \"firestore.rules\""));
        assertTrue("firebase.json must specify firestore indexes", firebaseJson.contains("\"indexes\": \"firestore.indexes.json\""));

        // Emulator ports
        assertTrue("firebase.json must configure emulators", firebaseJson.contains("\"emulators\""));
        assertTrue("firebase.json must configure firestore emulator", firebaseJson.contains("\"firestore\""));
        assertTrue("Firestore emulator must use port 8080", firebaseJson.contains("8080"));
        assertTrue("firebase.json must configure auth emulator", firebaseJson.contains("\"auth\""));
        assertTrue("Auth emulator must use port 9099", firebaseJson.contains("9099"));
    }

    private static String extractMatchBlock(String content, String collectionName) {
        Pattern pattern = Pattern.compile("match\\s+/" + collectionName + "/\\{[^}]+\\}\\s*\\{([\\s\\S]*?)\\n\\s{4}\\}");
        Matcher matcher = pattern.matcher(content);
        if (matcher.find()) {
            return matcher.group(1);
        }
        // Fallback: search substring from match declaration
        int start = content.indexOf("match /" + collectionName);
        assertTrue("Match block for " + collectionName + " should exist", start >= 0);
        int openBrace = content.indexOf('{', start);
        int nextMatch = content.indexOf("match /", openBrace + 1);
        if (nextMatch > 0) {
            return content.substring(start, nextMatch);
        }
        return content.substring(start);
    }

    private static void assertMatchBlockEnforcesAgentOwnership(String collectionName, String block) {
        assertTrue(collectionName + " must check agent ownership on create",
                block.contains("isOwner(request.resource.data.agentId)") ||
                        block.contains("request.auth.uid == request.resource.data.agentId"));
        assertTrue(collectionName + " must check agent ownership on read",
                block.contains("isOwner(resource.data.agentId)") ||
                        block.contains("request.auth.uid == resource.data.agentId"));
        assertTrue(collectionName + " must check agent ownership on delete",
                block.contains("isOwner(resource.data.agentId)") ||
                        block.contains("request.auth.uid == resource.data.agentId"));
    }

    private static void assertUpdateEnforcesAgentImmutability(String collectionName, String block) {
        assertTrue(collectionName + " update must check agent ownership",
                block.contains("isOwner(resource.data.agentId)") ||
                        block.contains("request.auth.uid == resource.data.agentId"));
        assertTrue(collectionName + " update must enforce agentId unchanged",
                block.contains("agentIdUnchanged()") ||
                        block.contains("request.resource.data.agentId == resource.data.agentId"));
    }
}
