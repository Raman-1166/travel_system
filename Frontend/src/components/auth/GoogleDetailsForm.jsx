import { useState } from "react";
import { User, Mail, Building2, ArrowRight, CheckCircle2 } from "lucide-react";
import { DEPARTMENTS } from "../../constants/departments";

const GoogleDetailsForm = ({
    email,
    initialName,
    loading,
    error,
    onSubmit,
    onCancel,
}) => {
    const [name, setName] = useState(initialName || "");
    const [department, setDepartment] = useState("");
    const [localError, setLocalError] = useState("");

    const handleSubmit = (e) => {
        e.preventDefault();
        setLocalError("");

        const trimmedName = name.trim();
        const trimmedDepartment = department.trim();

        if (!trimmedName || !trimmedDepartment) {
            setLocalError("Name and department are required");
            return;
        }

        onSubmit({ name: trimmedName, department: trimmedDepartment });
    };

    const displayError = localError || error;

    return (
        <form onSubmit={handleSubmit} autoComplete="off" className="space-y-4">
            <div className="bg-blue-50 border border-blue-200 rounded-xl px-4 py-3 text-xs text-blue-700 flex items-center gap-2">
                <CheckCircle2 size={16} className="shrink-0 text-blue-600" />
                <span>Google verified your email. Complete these details to continue.</span>
            </div>

            <div className="relative">
                <Mail className="absolute left-3.5 top-1/2 -translate-y-1/2 text-slate-400" size={18} />
                <input
                    type="email"
                    value={email}
                    readOnly
                    className="w-full border border-slate-200 rounded-xl pl-10 pr-4 py-3 text-sm bg-slate-100 text-slate-500 outline-none cursor-not-allowed"
                />
            </div>

            <div className="relative">
                <User className="absolute left-3.5 top-1/2 -translate-y-1/2 text-slate-400" size={18} />
                <input
                    type="text"
                    name="name"
                    autoComplete="off"
                    placeholder="Full name"
                    className="w-full border border-slate-200 rounded-xl pl-10 pr-4 py-3 text-sm bg-slate-50 focus:bg-white focus:border-blue-400 focus:ring-2 focus:ring-blue-100 outline-none transition"
                    value={name}
                    onChange={(e) => {
                        setName(e.target.value);
                        if (localError) setLocalError("");
                    }}
                    required
                />
            </div>

            <div className="relative">
                <Building2 className="absolute left-3.5 top-1/2 -translate-y-1/2 text-slate-400 pointer-events-none" size={18} />
                <select
                    name="department"
                    autoComplete="off"
                    className={`w-full border border-slate-200 rounded-xl pl-10 pr-4 py-3 text-sm bg-slate-50 focus:bg-white focus:border-blue-400 focus:ring-2 focus:ring-blue-100 outline-none transition ${
                        department ? "text-slate-800" : "text-slate-400"
                    }`}
                    value={department}
                    onChange={(e) => {
                        setDepartment(e.target.value);
                        if (localError) setLocalError("");
                    }}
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

            {displayError && (
                <div className="bg-red-50 border border-red-200 text-red-500 rounded-xl px-4 py-2.5 text-sm">
                    {displayError}
                </div>
            )}

            <button
                type="submit"
                disabled={loading}
                className="w-full bg-linear-to-r from-blue-600 to-indigo-600 hover:from-blue-700 hover:to-indigo-700 text-white py-3 rounded-xl font-medium text-sm flex items-center justify-center gap-2 shadow-lg shadow-blue-200 transition disabled:opacity-70"
            >
                {loading ? "Saving..." : "Continue"}
                {!loading && <ArrowRight size={16} />}
            </button>

            <button
                type="button"
                onClick={onCancel}
                className="w-full text-center text-xs text-slate-500 hover:text-slate-700 py-1 transition"
            >
                Cancel / use a different account
            </button>
        </form>
    );
};

export default GoogleDetailsForm;
