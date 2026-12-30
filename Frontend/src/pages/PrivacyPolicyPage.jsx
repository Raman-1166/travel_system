import { Link } from "react-router-dom";
import { Globe, ArrowLeft } from "lucide-react";

const PrivacyPolicyPage = () => {
    return (
        <div className="min-h-screen bg-slate-50 py-12 px-6">
            <div className="max-w-3xl mx-auto bg-white border border-slate-200 rounded-2xl shadow-sm p-8 sm:p-10">
                <div className="flex items-center justify-between gap-4 mb-8">
                    <div className="flex items-center gap-3">
                        <div className="w-10 h-10 rounded-xl bg-linear-to-br from-blue-600 to-indigo-600 flex items-center justify-center shadow-lg shadow-blue-200">
                            <Globe className="text-white" size={20} />
                        </div>
                        <div>
                            <p className="text-base font-bold text-slate-800 tracking-tight">
                                Corporate Travel Hub
                            </p>
                            <p className="text-xs text-slate-400">Travel Management System</p>
                        </div>
                    </div>

                    <Link
                        to="/login"
                        className="inline-flex items-center gap-1.5 text-sm font-medium text-blue-600 hover:text-blue-700"
                    >
                        <ArrowLeft size={16} />
                        Back to Sign In
                    </Link>
                </div>

                <h1 className="text-3xl font-bold text-slate-800 mb-2">Privacy Policy</h1>
                <p className="text-sm text-slate-400 mb-8">Last updated: December 30, 2026</p>

                <div className="space-y-6 text-sm leading-relaxed text-slate-600">
                    <section>
                        <h2 className="text-base font-semibold text-slate-800 mb-2">
                            1. Information We Collect
                        </h2>
                        <p>
                            When you use Corporate Travel Hub (Travel Management System), we collect
                            the information needed to manage corporate travel and reimbursements:
                            your name, email address, department, assigned role, travel requests,
                            day-by-day itineraries, expense records, and uploaded receipt files
                            (PDF, JPG, or PNG).
                        </p>
                    </section>

                    <section>
                        <h2 className="text-base font-semibold text-slate-800 mb-2">
                            2. Google Sign-In Data
                        </h2>
                        <p>
                            If you choose <strong>Continue with Google</strong>, we verify your
                            Google ID token on our server and receive only your verified email
                            address and display name. We do not request access to your Gmail,
                            Google Drive, Contacts, Calendar, or any other Google services.
                        </p>
                    </section>

                    <section>
                        <h2 className="text-base font-semibold text-slate-800 mb-2">
                            3. How We Use Information
                        </h2>
                        <p>
                            Your information is used strictly to authenticate your account, enforce
                            role-based access control (Employee, Manager, Finance, and Admin),
                            process travel approvals and reimbursements, and maintain audit logs.
                            We do not sell your personal information or share it with advertisers.
                        </p>
                    </section>

                    <section>
                        <h2 className="text-base font-semibold text-slate-800 mb-2">
                            4. Storage &amp; Security
                        </h2>
                        <p>
                            Passwords are stored as salted BCrypt hashes and are never returned by
                            API responses. Sessions use signed JWT tokens, and uploaded receipts are
                            served only through authenticated endpoints restricted to the expense
                            owner and authorized reviewers (Manager, Finance, or Admin).
                        </p>
                    </section>

                    <section>
                        <h2 className="text-base font-semibold text-slate-800 mb-2">
                            5. Access &amp; Deletion Requests
                        </h2>
                        <p>
                            To update or remove your account or travel records, please contact your
                            organization&apos;s Travel Management System administrator.
                        </p>
                    </section>
                </div>
            </div>
        </div>
    );
};

export default PrivacyPolicyPage;
