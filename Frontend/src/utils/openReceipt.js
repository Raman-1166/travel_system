import toast from "react-hot-toast";
import apiClient from "../services/apiClient";

export const openReceipt = async (receiptUrl) => {
  if (!receiptUrl) return;
  const apiPath = receiptUrl.startsWith("/api/")
    ? receiptUrl.slice(4)
    : receiptUrl;

  try {
    const res = await apiClient.get(apiPath, { responseType: "blob" });
    const blobUrl = URL.createObjectURL(res.data);
    const opened = window.open(blobUrl, "_blank", "noopener,noreferrer");
    if (!opened) {
      toast.error("Popup blocked. Please allow popups to view the receipt.");
      URL.revokeObjectURL(blobUrl);
      return;
    }
    setTimeout(() => URL.revokeObjectURL(blobUrl), 60000);
  } catch (err) {
    if (err?.response?.status === 404) {
      toast.error("Receipt file not found");
    } else if (err?.response?.status !== 401 && err?.response?.status !== 403) {
      toast.error("Failed to open receipt");
    }
  }
};
