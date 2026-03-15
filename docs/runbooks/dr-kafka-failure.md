# Runbook: Falla de Kafka (Amazon MSK)

**RTO**: 15 minutos
**RPO**: Mensajes en DLQ procesados tras recuperación (0 pérdida de datos)

---

## 1. Detección

- **CloudWatch Alarm**: `kafka/ActiveControllerCount` = 0 o `kafka/UnderReplicatedPartitions` > 0
- **Síntoma**: Consumers Spring Kafka logean `org.apache.kafka.common.errors.DisconnectException`
- **Verificar estado MSK**:
  ```bash
  aws kafka describe-cluster \
    --cluster-arn <msk_cluster_arn> \
    --query 'ClusterInfo.State'
  ```

---

## 2. Reemplazo de Broker MSK

MSK gestiona el reemplazo de brokers automáticamente. Si un broker falla:

1. AWS detecta la falla y lanza un broker de reemplazo (~5-10 min).
2. Verificar que todos los brokers están activos:
   ```bash
   aws kafka list-nodes \
     --cluster-arn <msk_cluster_arn> \
     --query 'NodeInfoList[*].[BrokerNodeInfo.BrokerId,BrokerNodeInfo.CurrentBrokerSoftwareInfo.KafkaVersion]'
   ```
3. Si el reemplazo no ocurre automáticamente, contactar AWS Support (MSK es managed service).

---

## 3. Recuperación de Consumer Group Offsets

Si los consumers perdieron su posición:

```bash
# Ver offsets actuales de consumer groups
kafka-consumer-groups.sh \
  --bootstrap-server <broker_endpoints> \
  --describe \
  --group <consumer_group_id>

# Resetear offset al último mensaje disponible (evitar reprocesar)
kafka-consumer-groups.sh \
  --bootstrap-server <broker_endpoints> \
  --group <consumer_group_id> \
  --topic <topic_name> \
  --reset-offsets \
  --to-latest \
  --execute
```

---

## 4. Procesamiento de Dead Letter Queue (DLQ)

Los mensajes fallidos se enrutan a topics `*.dlq` (ej: `user.registered.dlq`).

```bash
# Ver mensajes en DLQ
kafka-console-consumer.sh \
  --bootstrap-server <broker_endpoints> \
  --topic user.registered.dlq \
  --from-beginning \
  --max-messages 100

# Reenviar mensajes de DLQ al topic original
kafka-console-consumer.sh \
  --bootstrap-server <broker_endpoints> \
  --topic user.registered.dlq \
  --from-beginning | \
kafka-console-producer.sh \
  --bootstrap-server <broker_endpoints> \
  --topic user.registered
```

---

## 5. Verificación Post-Recuperación

```bash
# Confirmar que no hay particiones bajo-replicadas
aws cloudwatch get-metric-statistics \
  --namespace AWS/Kafka \
  --metric-name UnderReplicatedPartitions \
  --dimensions Name=Cluster\ Name,Value=<cluster_name> \
  --start-time $(date -u -d '5 minutes ago' +%Y-%m-%dT%H:%M:%SZ) \
  --end-time $(date -u +%Y-%m-%dT%H:%M:%SZ) \
  --period 60 \
  --statistics Maximum

# Verificar que los consumers están procesando
kubectl logs -n linkedin-clone -l app=notification-service --tail=50 | grep "Received event"
```
