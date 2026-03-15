# Runbook: Falla de Región AWS

**RTO**: 4 horas
**RPO**: 1 hora (backups horarios + S3 cross-region replication continua)

---

## 1. Detección

- **Route 53 Health Check**: falla en el endpoint primario (us-east-1)
- **CloudWatch**: alarmas de múltiples servicios en la región primaria
- **Verificar estado de la región**:
  ```bash
  # Verificar health checks de Route 53
  aws route53 list-health-checks \
    --query 'HealthChecks[*].[Id,HealthCheckConfig.FullyQualifiedDomainName,HealthCheckConfig.Type]'

  aws route53 get-health-check-status \
    --health-check-id <health_check_id>
  ```

---

## 2. Activar DNS Failover via Route 53

Route 53 con health checks activa el failover automáticamente si está configurado.
Para failover manual:

```bash
# Cambiar el registro DNS al endpoint de la región secundaria (us-west-2)
aws route53 change-resource-record-sets \
  --hosted-zone-id <hosted_zone_id> \
  --change-batch '{
    "Changes": [{
      "Action": "UPSERT",
      "ResourceRecordSet": {
        "Name": "api.linkedin-clone.com",
        "Type": "A",
        "AliasTarget": {
          "HostedZoneId": "<us_west_2_alb_hosted_zone_id>",
          "DNSName": "<us_west_2_alb_dns>",
          "EvaluateTargetHealth": true
        }
      }
    }]
  }'
```

---

## 3. Promover Réplica RDS en us-west-2

```bash
# 1. Verificar réplica de lectura en us-west-2
aws rds describe-db-instances \
  --region us-west-2 \
  --query 'DBInstances[?ReadReplicaSourceDBInstanceIdentifier!=null].[DBInstanceIdentifier,DBInstanceStatus]'

# 2. Promover réplica a instancia primaria
aws rds promote-read-replica \
  --region us-west-2 \
  --db-instance-identifier <name_prefix>-mysql-replica

# 3. Esperar a que esté disponible (~5-10 min)
aws rds wait db-instance-available \
  --region us-west-2 \
  --db-instance-identifier <name_prefix>-mysql-replica

# 4. Actualizar secret con nuevo endpoint
aws secretsmanager update-secret \
  --region us-west-2 \
  --secret-id <name_prefix>/rds/master-password \
  --secret-string '{"host":"<new_us_west_2_endpoint>","password":"<password>"}'
```

---

## 4. Verificar S3 Cross-Region Replication

```bash
# Verificar que el bucket réplica en us-west-2 tiene los objetos recientes
aws s3 ls s3://<name_prefix>-media-replica-<account_id>/ \
  --region us-west-2 \
  --recursive \
  --human-readable | tail -20

# Actualizar CloudFront para apuntar al bucket réplica si es necesario
aws cloudfront create-invalidation \
  --distribution-id <distribution_id> \
  --paths "/*"
```

---

## 5. Activar EKS en Región Secundaria (us-west-2)

```bash
# 1. Actualizar kubeconfig para el cluster en us-west-2
aws eks update-kubeconfig \
  --region us-west-2 \
  --name <name_prefix>-eks-cluster

# 2. Verificar nodos disponibles
kubectl get nodes

# 3. Aplicar manifiestos (si no están ya desplegados via GitOps)
kubectl apply -f infrastructure/k8s/ --recursive

# 4. Verificar que todos los pods están Running
kubectl get pods -n linkedin-clone

# 5. Actualizar ConfigMaps con endpoints de us-west-2
kubectl set env deployment/auth-service \
  -n linkedin-clone \
  DB_HOST=<us_west_2_rds_endpoint> \
  REDIS_HOST=<us_west_2_elasticache_endpoint>

# 6. Reiniciar todos los deployments
kubectl rollout restart deployment -n linkedin-clone
```

---

## 6. Verificación Post-Failover

```bash
# Smoke tests básicos
curl -f https://api.linkedin-clone.com/actuator/health
curl -f https://api.linkedin-clone.com/auth/health

# Verificar métricas en CloudWatch us-west-2
aws cloudwatch get-metric-statistics \
  --region us-west-2 \
  --namespace AWS/ApplicationELB \
  --metric-name HTTPCode_Target_5XX_Count \
  --start-time $(date -u -d '5 minutes ago' +%Y-%m-%dT%H:%M:%SZ) \
  --end-time $(date -u +%Y-%m-%dT%H:%M:%SZ) \
  --period 60 \
  --statistics Sum
```

---

## 7. Comunicación

1. Notificar al equipo via Slack `#incidents` con ETA de recuperación.
2. Actualizar status page con estado del incidente.
3. Post-mortem dentro de las 48 horas siguientes.
