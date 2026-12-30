import { useState } from "react";
import { Link, useNavigate } from "react-router-dom";
import { useDispatch, useSelector } from "react-redux";
import { GoogleLogin } from "@react-oauth/google";
import toast from "react-hot-toast";
import { DEPARTMENTS } from "../../constants/departments";
import { googleLoginUser, completeGoogleSignup, clearAuthError } from "../../features/auth/authSlice";
import GoogleDetailsForm from "../../components/auth/GoogleDetailsForm";
import {
    User,
    Mail,
    Lock,
    Building2,
    ArrowRight,
    Globe,
    MapPin,
    Plane,
    Shield,
    CheckCircle2,
} from "lucide-react";

const API_BASE_URL =
    import.meta.env.VITE_API_BASE_URL ||
    "http://localhost:8080/api";

const GOOGLE_CLIENT_ID = import.meta.env.VITE_GOOGLE_CLIENT_ID || "";

const RegisterPage = () => {
    const dispatch = useDispatch();
    const navigate = useNavigate();
    const { loading: authLoading } = useSelector((state) => state.auth);
    const [form, setForm] = useState({
        name: "",
        email: "",
        password: "",
        department: "",
    });
    const [loading, setLoading] = useState(false);
    const [error, setError] = useState("");
    const [successMessage, setSuccessMessage] = useState("");
    const [googleSetup, setGoogleSetup] = useState(null);

    const handleChange = (field) => (e) => {
        setForm((prev) => ({ ...prev, [field]: e.target.value }));
        if (error) setError("");
    };

    const handleRegister = async (e) => {
        e.preventDefault();
        setError("");
        setSuccessMessage("");

        const payload = {
            name: form.name.trim(),
            email: form.email.trim().toLowerCase(),
            password: form.password.trim(),
            department: form.department.trim(),
        };

        if (!payload.name || !payload.email || !payload.password || !payload.department) {
            setError("All fields are required");
            return;
        }

        if (payload.password.length < 8) {
            setError("Password must be at least 8 characters");
            return;
        }

        setLoading(true);
        try {
            const response = await fetch(`${API_BASE_URL}/auth/register`, {
                method: "POST",
                headers: {
                    "Content-Type": "application/json",
                },
                body: JSON.stringify(payload),
            });

            const data = await response.json().catch(() => null);

            if (!response.ok) {
                const msg =
                    (typeof data === "string" ? data : data?.message) ||
                    "Registration failed";
                setError(msg);
                return;
            }

            const msg = data?.message || "Account created successfully. You can sign in now.";
            setSuccessMessage(msg);
            setForm({ name: "", email: "", password: "", department: "" });
            toast.success(msg);
        } catch (err) {
            setError(err?.message || "Unable to connect to server.");
        } finally {
            setLoading(false);
        }
    };

    const handleGoogleSuccess = async (credentialResponse) => {
        setError("");
        setSuccessMessage("");
        setGoogleSetup(null);
        if (!credentialResponse?.credential) {
            setError("Google sign-up failed");
            return;
        }
        const res = await dispatch(googleLoginUser(credentialResponse.credential));
        const payload = res.payload;
        if (payload?.token) {
            toast.success("Login successful!");
            switch (payload.role) {
                case "ADMIN": navigate("/admin/dashboard"); break;
                case "EMPLOYEE": navigate("/employee/dashboard"); break;
                case "MANAGER": navigate("/manager/dashboard"); break;
                case "FINANCE": navigate("/finance/dashboard"); break;
                default: navigate("/login");
            }
        } else if (payload?.needsDetails) {
            setGoogleSetup({
                credential: credentialResponse.credential,
                email: payload.email,
                name: payload.name || "",
            });
        } else if (payload?.pendingApproval) {
            const msg = payload.message || "Account created successfully. You can sign in now.";
            setSuccessMessage(msg);
            toast.success(msg);
        } else {
            setError(typeof payload === "string" ? payload : "Google sign-up failed");
        }
    };

    const handleCompleteGoogle = async ({ name, department }) => {
        if (!googleSetup?.credential) return;
        setError("");
        const res = await dispatch(completeGoogleSignup({
            credential: googleSetup.credential,
            name,
            department,
        }));
        const payload = res.payload;
        if (payload?.token) {
            setGoogleSetup(null);
            toast.success("Account created successfully!");
            switch (payload.role) {
                case "ADMIN": navigate("/admin/dashboard"); break;
                case "EMPLOYEE": navigate("/employee/dashboard"); break;
                case "MANAGER": navigate("/manager/dashboard"); break;
                case "FINANCE": navigate("/finance/dashboard"); break;
                default: navigate("/login");
            }
        } else if (payload?.pendingApproval) {
            const msg = payload.message || "Account created successfully. You can sign in now.";
            setGoogleSetup(null);
            setSuccessMessage(msg);
            toast.success(msg);
        } else {
            setError(typeof payload === "string" ? payload : "Failed to complete Google sign-up");
        }
    };

    const handleCancelGoogleSetup = () => {
        setGoogleSetup(null);
        setError("");
        dispatch(clearAuthError());
    };

    return (
        <div className="min-h-screen bg-white flex">
            <div className="hidden lg:flex w-[60%] bg-linear-to-br from-slate-50 via-white to-slate-100 relative overflow-hidden flex-col justify-center px-16 py-12">
                <div
                    className="absolute inset-0 opacity-30"
                    style={{
                        backgroundImage:
                            "radial-gradient(circle at 20px 20px, rgba(100,116,139,0.08) 1px, transparent 1px)",
                        backgroundSize: "40px 40px",
                    }}
                />
                <div className="absolute -top-32 -right-32 w-80 h-80 rounded-full bg-slate-100/50" />
                <div className="absolute -bottom-20 -left-20 w-60 h-60 rounded-full bg-slate-200/40" />

                <div className="relative z-10 max-w-lg">
                    <div className="flex items-center gap-3 mb-12">
                        <div className="w-10 h-10 rounded-xl bg-linear-to-br from-blue-600 to-indigo-600 flex items-center justify-center shadow-lg shadow-blue-200">
                            <Globe className="text-white" size={22} />
                        </div>
                        <div>
                            <h2 className="text-lg font-bold text-slate-800 tracking-tight">
                                Corporate Travel Hub
                            </h2>
                            <p className="text-xs text-slate-400">Travel Management System</p>
                        </div>
                    </div>

                    <h1 className="text-4xl font-bold text-slate-800 leading-tight mb-4">
                        Request Employee<br />Access
                    </h1>
                    <p className="text-slate-500 text-base leading-relaxed mb-10">
                        Register for an employee account. Once an administrator approves
                        your account, you can submit travel requests, build itineraries,
                        and track reimbursements.
                    </p>

                    <div className="grid grid-cols-3 gap-4">
                        {[
                            { icon: Plane, label: "Travel Requests", desc: "Submit & track" },
                            { icon: MapPin, label: "Itineraries", desc: "Plan your trip" },
                            { icon: Shield, label: "Instant Access", desc: "Ready to start" },
                        ].map((f) => (
                            <div
                                key={f.label}
                                className="bg-white/80 backdrop-blur rounded-2xl border border-slate-200 p-4"
                            >
                                <div className="w-9 h-9 rounded-xl bg-blue-50 flex items-center justify-center mb-3">
                                    <f.icon size={18} className="text-blue-600" />
                                </div>
                                <p className="text-sm font-semibold text-slate-800">{f.label}</p>
                                <p className="text-xs text-slate-400">{f.desc}</p>
                            </div>
                        ))}
                    </div>

                    <p className="text-xs text-slate-300 mt-12">
                        &copy; 2026 Corporate Travel Hub. All rights reserved.
                    </p>
                </div>
            </div>

            <div className="w-full lg:w-[40%] min-h-screen flex items-center justify-center p-6 bg-slate-50 lg:bg-white">
                <div className="w-full max-w-sm">
                    <div className="lg:hidden flex items-center gap-3 mb-10">
                        <div className="w-9 h-9 rounded-xl bg-linear-to-br from-blue-600 to-indigo-600 flex items-center justify-center shadow-lg shadow-blue-200">
                            <Globe className="text-white" size={20} />
                        </div>
                        <div>
                            <p className="text-base font-bold text-slate-800">
                                Corporate Travel Hub
                            </p>
                            <p className="text-[11px] text-slate-400">
                                Corporate Travel Management
                            </p>
                        </div>
                    </div>

                    <h2 className="text-2xl font-bold text-slate-800 mb-1">
                        {googleSetup ? "Complete Your Details" : "Create Account"}
                    </h2>
                    <p className="text-sm text-slate-400 mb-8">
                        {googleSetup
                            ? "Confirm your name and select your department to continue"
                            : "Create your Employee account and start right away"}
                    </p>

                    {successMessage ? (
                        <div className="bg-green-50 border border-green-200 rounded-2xl p-6 text-center space-y-4">
                            <CheckCircle2 className="mx-auto text-green-600" size={40} />
                            <div>
                                <p className="text-base font-semibold text-green-800">
                                    Registration Submitted
                                </p>
                                <p className="text-sm text-green-700 mt-1">
                                    {successMessage}
                                </p>
                            </div>
                            <Link
                                to="/login"
                                className="inline-flex items-center justify-center gap-2 w-full bg-linear-to-r from-blue-600 to-indigo-600 hover:from-blue-700 hover:to-indigo-700 text-white py-3 rounded-xl font-medium text-sm shadow-lg shadow-blue-200 transition"
                            >
                                Back to Sign In
                                <ArrowRight size={16} />
                            </Link>
                        </div>
                    ) : googleSetup ? (
                        <GoogleDetailsForm
                            email={googleSetup.email}
                            initialName={googleSetup.name}
                            loading={authLoading}
                            error={error}
                            onSubmit={handleCompleteGoogle}
                            onCancel={handleCancelGoogleSetup}
                        />
                    ) : (
                        <form onSubmit={handleRegister} autoComplete="off" className="space-y-4">
                            <div className="relative">
                                <User
                                    className="absolute left-3.5 top-1/2 -translate-y-1/2 text-slate-400"
                                    size={18}
                                />
                                <input
                                    type="text"
                                    name="name"
                                    autoComplete="off"
                                    placeholder="Full name"
                                    className="w-full border border-slate-200 rounded-xl pl-10 pr-4 py-3 text-sm bg-slate-50 focus:bg-white focus:border-blue-400 focus:ring-2 focus:ring-blue-100 outline-none transition"
                                    value={form.name}
                                    onChange={handleChange("name")}
                                    required
                                />
                            </div>

                            <div className="relative">
                                <Mail
                                    className="absolute left-3.5 top-1/2 -translate-y-1/2 text-slate-400"
                                    size={18}
                                />
                                <input
                                    type="email"
                                    name="register-email"
                                    autoComplete="off"
                                    placeholder="Email address"
                                    className="w-full border border-slate-200 rounded-xl pl-10 pr-4 py-3 text-sm bg-slate-50 focus:bg-white focus:border-blue-400 focus:ring-2 focus:ring-blue-100 outline-none transition"
                                    value={form.email}
                                    onChange={handleChange("email")}
                                    required
                                />
                            </div>

                            <div className="relative">
                                <Building2
                                    className="absolute left-3.5 top-1/2 -translate-y-1/2 text-slate-400 pointer-events-none"
                                    size={18}
                                />
                                <select
                                    name="department"
                                    autoComplete="off"
                                    className={`w-full border border-slate-200 rounded-xl pl-10 pr-4 py-3 text-sm bg-slate-50 focus:bg-white focus:border-blue-400 focus:ring-2 focus:ring-blue-100 outline-none transition ${
                                        form.department ? "text-slate-800" : "text-slate-400"
                                    }`}
                                    value={form.department}
                                    onChange={handleChange("department")}
                                    required
                                >
                                    <option value="">Select department</option>
                                    {DEPARTMENTS.map((dept) => (
                                        <option key={dept} value={dept} className="text-slate-800">
                                            {dept}
                                        </option>
                                    ))}
                                </select>
                            </div>

                            <div className="relative">
                                <Lock
                                    className="absolute left-3.5 top-1/2 -translate-y-1/2 text-slate-400"
                                    size={18}
                                />
                                <input
                                    type="password"
                                    name="new-password"
                                    autoComplete="new-password"
                                    placeholder="Password (min 8 characters)"
                                    className="w-full border border-slate-200 rounded-xl pl-10 pr-4 py-3 text-sm bg-slate-50 focus:bg-white focus:border-blue-400 focus:ring-2 focus:ring-blue-100 outline-none transition"
                                    value={form.password}
                                    onChange={handleChange("password")}
                                    required
                                />
                            </div>

                            {error && (
                                <div className="bg-red-50 border border-red-200 text-red-500 rounded-xl px-4 py-2.5 text-sm">
                                    {error}
                                </div>
                            )}

                            <button
                                type="submit"
                                disabled={loading}
                                className="w-full bg-linear-to-r from-blue-600 to-indigo-600 hover:from-blue-700 hover:to-indigo-700 text-white py-3 rounded-xl font-medium text-sm flex items-center justify-center gap-2 shadow-lg shadow-blue-200 transition disabled:opacity-70"
                            >
                                {loading ? "Registering..." : "Create Account"}
                                {!loading && <ArrowRight size={16} />}
                            </button>
                        </form>
                    )}

                    {!successMessage && !googleSetup && GOOGLE_CLIENT_ID && (
                        <div className="mt-5">
                            <div className="flex items-center gap-3 mb-4">
                                <div className="flex-1 h-px bg-slate-200" />
                                <span className="text-xs text-slate-400">OR</span>
                                <div className="flex-1 h-px bg-slate-200" />
                            </div>
                            <div className="flex justify-center">
                                <GoogleLogin
                                    onSuccess={handleGoogleSuccess}
                                    onError={() => setError("Google sign-up failed")}
                                    theme="outline"
                                    size="large"
                                    text="signup_with"
                                    width="320"
                                />
                            </div>
                        </div>
                    )}

                    <div className="mt-8 pt-6 border-t border-slate-100 text-center">
                        <p className="text-sm text-slate-500">
                            Already have an account?{" "}
                            <Link
                                to="/login"
                                className="text-blue-600 hover:text-blue-700 font-medium"
                            >
                                Sign In
                            </Link>
                        </p>
                    </div>
                </div>
            </div>
        </div>
    );
};

export default RegisterPage;
