import {
    createSlice,
    createAsyncThunk,
} from "@reduxjs/toolkit";

const API_BASE_URL =
    import.meta.env.VITE_API_BASE_URL ||
    "http://localhost:8080/api";

export const loginUser = createAsyncThunk(

    "auth/loginUser",

    async (credentials, { rejectWithValue }) => {

        try {

            const response = await fetch(
                `${API_BASE_URL}/auth/login`,
                {
                    method: "POST",
                    headers: {
                        "Content-Type":
                            "application/json",
                    },
                    body: JSON.stringify(credentials),
                }
            );

            const data = await response.json().catch(() => null);

            if (!response.ok) {
                return rejectWithValue(
                    (typeof data === "string" ? data : data?.message) ||
                    "Login failed"
                );
            }

            return data;

        } catch (error) {

            return rejectWithValue(
                error?.message || "Login failed"
            );
        }
    }
);

export const googleLoginUser = createAsyncThunk(

    "auth/googleLoginUser",

    async (credential, { rejectWithValue }) => {

        try {

            const response = await fetch(
                `${API_BASE_URL}/auth/google`,
                {
                    method: "POST",
                    headers: {
                        "Content-Type": "application/json",
                    },
                    body: JSON.stringify({ credential }),
                }
            );

            const data = await response.json().catch(() => null);

            if (!response.ok) {
                return rejectWithValue(
                    (typeof data === "string" ? data : data?.message) ||
                    "Google sign-in failed"
                );
            }

            return data;

        } catch (error) {

            return rejectWithValue(
                error?.message || "Google sign-in failed"
            );
        }
    }
);

export const completeGoogleSignup = createAsyncThunk(

    "auth/completeGoogleSignup",

    async ({ credential, name, department }, { rejectWithValue }) => {

        try {

            const response = await fetch(
                `${API_BASE_URL}/auth/google/complete`,
                {
                    method: "POST",
                    headers: {
                        "Content-Type": "application/json",
                    },
                    body: JSON.stringify({ credential, name, department }),
                }
            );

            const data = await response.json().catch(() => null);

            if (!response.ok) {
                return rejectWithValue(
                    (typeof data === "string" ? data : data?.message) ||
                    "Failed to complete Google sign-up"
                );
            }

            return data;

        } catch (error) {

            return rejectWithValue(
                error?.message || "Failed to complete Google sign-up"
            );
        }
    }
);

const initialState = {

    user: JSON.parse(
        localStorage.getItem("user")
    ) || null,

    token:
        localStorage.getItem("token") || null,

    role:
        localStorage.getItem("role") || null,

    loading: false,

    error: null,
};

const authSlice = createSlice({

    name: "auth",

    initialState,

    reducers: {

        logout: (state) => {

            state.user = null;

            state.token = null;

            state.role = null;

            state.loading = false;

            state.error = null;

            localStorage.removeItem("token");

            localStorage.removeItem("role");

            localStorage.removeItem("user");
        },

        clearAuthError: (state) => {

            state.error = null;
        },
    },

    extraReducers: (builder) => {

        builder

            .addCase(
                loginUser.pending,

                (state) => {

                    state.loading = true;

                    state.error = null;
                }
            )

            .addCase(
                loginUser.fulfilled,

                (state, action) => {

                    state.loading = false;

                    state.token =
                        action.payload.token;

                    state.role =
                        action.payload.role;

                    state.user = {

                        email:
                            action.payload.email,

                        name:
                            action.payload.name,
                    };

                    localStorage.setItem(
                        "token",
                        action.payload.token
                    );

                    localStorage.setItem(
                        "role",
                        action.payload.role
                    );

                    localStorage.setItem(
                        "user",
                        JSON.stringify(state.user)
                    );
                }
            )

            .addCase(
                loginUser.rejected,

                (state, action) => {

                    state.loading = false;

                    state.error = action.payload;
                }
            )

            .addCase(
                googleLoginUser.pending,

                (state) => {

                    state.loading = true;

                    state.error = null;
                }
            )

            .addCase(
                googleLoginUser.fulfilled,

                (state, action) => {

                    state.loading = false;

                    if (action.payload?.token) {
                        state.token = action.payload.token;
                        state.role = action.payload.role;
                        state.user = {
                            email: action.payload.email,
                            name: action.payload.name,
                        };

                        localStorage.setItem("token", action.payload.token);
                        localStorage.setItem("role", action.payload.role);
                        localStorage.setItem("user", JSON.stringify(state.user));
                    }
                }
            )

            .addCase(
                googleLoginUser.rejected,

                (state, action) => {

                    state.loading = false;

                    state.error = action.payload;
                }
            )

            .addCase(
                completeGoogleSignup.pending,

                (state) => {

                    state.loading = true;

                    state.error = null;
                }
            )

            .addCase(
                completeGoogleSignup.fulfilled,

                (state, action) => {

                    state.loading = false;

                    if (action.payload?.token) {
                        state.token = action.payload.token;
                        state.role = action.payload.role;
                        state.user = {
                            email: action.payload.email,
                            name: action.payload.name,
                        };

                        localStorage.setItem("token", action.payload.token);
                        localStorage.setItem("role", action.payload.role);
                        localStorage.setItem("user", JSON.stringify(state.user));
                    }
                }
            )

            .addCase(
                completeGoogleSignup.rejected,

                (state, action) => {

                    state.loading = false;

                    state.error = action.payload;
                }
            );
    },
});

export const {

    logout,

    clearAuthError,

} = authSlice.actions;

export default authSlice.reducer;
