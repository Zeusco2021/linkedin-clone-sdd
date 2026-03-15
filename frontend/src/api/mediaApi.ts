import http from './httpClient'
import axios from 'axios'

export interface PresignedUrlResponse {
  uploadUrl: string
  objectKey: string
  cdnUrl: string
  mediaId: number
}

export interface MediaAsset {
  id: number
  cdnUrl: string
  mimeType: string
  status: string
}

export const mediaApi = {
  /**
   * Step 1: Request a presigned S3 URL from the Media Service.
   */
  getPresignedUrl: (mimeType: string, sizeBytes: number) =>
    http.post<PresignedUrlResponse>('/media/presigned-url', { mimeType, sizeBytes }).then(r => r.data),

  /**
   * Step 2: Upload the file directly to S3 using the presigned URL.
   * This call goes directly to S3, not through the API Gateway.
   */
  uploadToS3: (uploadUrl: string, file: File) =>
    axios.put(uploadUrl, file, {
      headers: { 'Content-Type': file.type },
    }),

  /**
   * Step 3: Confirm the upload so the Media Service triggers processing.
   */
  confirmUpload: (mediaId: number) =>
    http.post<MediaAsset>('/media/confirm', { mediaId }).then(r => r.data),

  /**
   * Full upload flow: presigned URL → S3 upload → confirm.
   * Returns the final CDN URL.
   */
  uploadFile: async (file: File): Promise<{ cdnUrl: string; mediaId: number }> => {
    const { uploadUrl, cdnUrl, mediaId } = await mediaApi.getPresignedUrl(file.type, file.size)
    await mediaApi.uploadToS3(uploadUrl, file)
    await mediaApi.confirmUpload(mediaId)
    return { cdnUrl, mediaId }
  },

  deleteMedia: (mediaId: number) =>
    http.delete(`/media/${mediaId}`),
}
