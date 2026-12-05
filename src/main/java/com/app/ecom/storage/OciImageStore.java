package com.app.ecom.storage;

import com.app.ecom.common.exception.StorageUnavailableException;
import com.oracle.bmc.Region;
import com.oracle.bmc.auth.BasicAuthenticationDetailsProvider;
import com.oracle.bmc.auth.ConfigFileAuthenticationDetailsProvider;
import com.oracle.bmc.auth.InstancePrincipalsAuthenticationDetailsProvider;
import com.oracle.bmc.auth.RegionProvider;
import com.oracle.bmc.model.BmcException;
import com.oracle.bmc.objectstorage.ObjectStorage;
import com.oracle.bmc.objectstorage.ObjectStorageClient;
import com.oracle.bmc.objectstorage.requests.GetNamespaceRequest;
import com.oracle.bmc.objectstorage.requests.PutObjectRequest;
import jakarta.annotation.PreDestroy;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.stereotype.Component;

import java.io.ByteArrayInputStream;
import java.io.IOException;

/**
 * Uploads images to an OCI Object Storage bucket.
 * <p>
 * On the OCI VM it signs in as the instance itself ({@code OCI_AUTH=instance-principal}, the default), so no keys are
 * stored on the server; the VM's dynamic group needs a policy allowing it to manage objects in the bucket.
 * For local runs use {@code OCI_AUTH=config-file}, which reads {@code ~/.oci/config}.
 * <p>
 * The client is created on the first upload, so the app starts even when OCI is unreachable.
 */
@Slf4j
@Component
@ConditionalOnExpression("!'${app.images.bucket:}'.isBlank()")
public class OciImageStore implements ImageStore {

    private final String bucket;
    private final String region;
    private final String auth;
    private final String configuredNamespace;

    private ObjectStorage client;
    private String namespace;
    private String publicBaseUrl;

    public OciImageStore(
        @Value("${app.images.bucket}") String bucket,
        @Value("${app.images.region:}") String region,
        @Value("${app.images.auth:instance-principal}") String auth,
        @Value("${app.images.namespace:}") String namespace
    ) {
        this.bucket = bucket.trim();
        this.region = region.trim();
        this.auth = auth.trim();
        this.configuredNamespace = namespace.trim();
    }

    @Override
    public String put(String objectName, String contentType, byte[] data) {
        ObjectStorage storage = client();
        try {
            storage.putObject(PutObjectRequest.builder()
                .namespaceName(namespace)
                .bucketName(bucket)
                .objectName(objectName)
                .contentType(contentType)
                .contentLength((long) data.length)
                .cacheControl("public, max-age=31536000, immutable") // names are random, so content never changes
                .putObjectBody(new ByteArrayInputStream(data))
                .build());
        } catch (BmcException e) {
            log.error("Upload of {} to bucket {} failed: {} {}", objectName, bucket, e.getStatusCode(), e.getServiceCode(), e);
            throw new StorageUnavailableException("The image couldn't be uploaded. Please try again.");
        }
        return publicBaseUrl + objectName;
    }

    private synchronized ObjectStorage client() {
        if (client != null) return client;
        try {
            BasicAuthenticationDetailsProvider provider = authProvider();
            Region resolvedRegion = !region.isEmpty() ? Region.fromRegionId(region)
                : provider instanceof RegionProvider rp ? rp.getRegion()
                : null;
            if (resolvedRegion == null) throw new IllegalStateException("Set OCI_REGION (app.images.region).");

            ObjectStorageClient created = ObjectStorageClient.builder().region(resolvedRegion).build(provider);
            namespace = configuredNamespace.isEmpty()
                ? created.getNamespace(GetNamespaceRequest.builder().build()).getValue()
                : configuredNamespace;
            // Public object URL. (client.getEndpoint() is a template, not a usable URL.)
            publicBaseUrl = "https://objectstorage." + resolvedRegion.getRegionId() + "."
                + resolvedRegion.getRealm().getSecondLevelDomain() + "/n/" + namespace + "/b/" + bucket + "/o/";
            client = created;
            log.info("Image uploads go to {}", publicBaseUrl);
            return client;
        } catch (Exception e) {
            log.error("Couldn't connect to OCI Object Storage (auth: {})", auth, e);
            throw new StorageUnavailableException("Image uploads are unavailable right now.");
        }
    }

    private BasicAuthenticationDetailsProvider authProvider() throws IOException {
        return switch (auth) {
            case "instance-principal" -> InstancePrincipalsAuthenticationDetailsProvider.builder().build();
            case "config-file" -> new ConfigFileAuthenticationDetailsProvider("DEFAULT");
            default -> throw new IllegalStateException("app.images.auth must be instance-principal or config-file, not " + auth);
        };
    }

    @PreDestroy
    synchronized void close() throws Exception {
        if (client != null) client.close();
    }
}
