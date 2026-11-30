package com.traveldesk.app.data.repository;

import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.auth.UserProfileChangeRequest;
import com.traveldesk.app.domain.model.Agent;

/**
 * Implementation of AuthRepository using Firebase Authentication.
 */
public class AuthRepositoryImpl implements AuthRepository {

    private final FirebaseAuth firebaseAuth;

    /**
     * Default constructor using standard FirebaseAuth singleton.
     */
    public AuthRepositoryImpl() {
        this(FirebaseAuth.getInstance());
    }

    /**
     * Constructor allowing injection of FirebaseAuth instance for testing.
     *
     * @param firebaseAuth Configured or mocked FirebaseAuth instance.
     */
    public AuthRepositoryImpl(FirebaseAuth firebaseAuth) {
        this.firebaseAuth = firebaseAuth;
    }

    @Override
    public Task<Agent> register(String fullName, String email, String password) {
        return firebaseAuth.createUserWithEmailAndPassword(email, password)
                .onSuccessTask(authResult -> {
                    FirebaseUser user = authResult != null ? authResult.getUser() : null;
                    if (user == null) {
                        return Tasks.forException(new IllegalStateException("User creation succeeded but FirebaseUser is null."));
                    }
                    UserProfileChangeRequest profileUpdates = new UserProfileChangeRequest.Builder()
                            .setDisplayName(fullName)
                            .build();
                    return user.updateProfile(profileUpdates)
                            .onSuccessTask(aVoid -> Tasks.forResult(new Agent(user.getUid(), user.getEmail(), fullName)));
                });
    }

    @Override
    public Task<Agent> login(String email, String password) {
        return firebaseAuth.signInWithEmailAndPassword(email, password)
                .onSuccessTask(authResult -> {
                    FirebaseUser user = authResult != null ? authResult.getUser() : firebaseAuth.getCurrentUser();
                    if (user == null) {
                        return Tasks.forException(new IllegalStateException("Login succeeded but current user is null."));
                    }
                    return Tasks.forResult(new Agent(user.getUid(), user.getEmail(), user.getDisplayName()));
                });
    }

    @Override
    public void logout() {
        firebaseAuth.signOut();
    }

    @Override
    public Task<Void> resetPassword(String email) {
        return firebaseAuth.sendPasswordResetEmail(email);
    }

    @Override
    public String getCurrentAgentId() {
        FirebaseUser user = firebaseAuth.getCurrentUser();
        return user != null ? user.getUid() : null;
    }

    @Override
    public String getCurrentAgentName() {
        FirebaseUser user = firebaseAuth.getCurrentUser();
        return user != null ? user.getDisplayName() : null;
    }

    @Override
    public Agent getCurrentAgent() {
        FirebaseUser user = firebaseAuth.getCurrentUser();
        if (user == null) {
            return null;
        }
        return new Agent(user.getUid(), user.getEmail(), user.getDisplayName());
    }

    @Override
    public Task<Agent> updateAgentName(String fullName) {
        FirebaseUser user = firebaseAuth.getCurrentUser();
        if (user == null) {
            return Tasks.forException(new IllegalStateException("No authenticated user."));
        }
        UserProfileChangeRequest profileUpdates = new UserProfileChangeRequest.Builder()
                .setDisplayName(fullName != null ? fullName.trim() : "")
                .build();
        return user.updateProfile(profileUpdates)
                .onSuccessTask(aVoid -> Tasks.forResult(new Agent(user.getUid(), user.getEmail(), user.getDisplayName())));
    }

    @Override
    public boolean isUserLoggedIn() {
        return firebaseAuth.getCurrentUser() != null;
    }
}
