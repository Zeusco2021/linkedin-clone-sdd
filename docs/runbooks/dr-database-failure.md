# Runbook: Falla de Base de Datos (RDS MySQL)

**RTO**: 2 minutos (failover automático Multi-AZ) / 30 minutos (restauración manual)
**RPO**: 1 hora (backups horarios via AWS Backup)

---

## 1. Detección

- **CloudWatch Alarm**: `RDS/DatabaseConnections` cae a 0 o `RDS/FreeStorageSpace` < 10%
- **Health Check**: Spring Boot Actuator `/actuator/health` retorna `DOWN` en todos los pods
- **Síntoma**: Errores `com.mysql.cj.jdbc.exceptions.CommunicationsException` en logs
- **Verificar estado RDS**:
  ```bash
  aws rds describe-db-instances \
    --db-instance-identifier <name_prefix>-mysql \
    --query 'DBInstances[0].DBInstanceStatus'
  ```

---

## 2. Failover Automático Multi-AZ (RTO ~2 min)

RDS Multi-AZ realiza failover automático cuando detecta falla en la instancia primaria.

1. AWS promueve la réplica standby automáticamente (~60-120 segundos).
2. El endpoint DNS de RDS apunta a la nueva primaria sin cambios en la aplicación.
3. Verificar que el failover completó:
   ```bash
   aws rds describe-events \
     --source-identifier <name_prefix>-mysql \
     --source-type db-instance \
     --duration 60
   ```
4. Confirmar que los pods reconectan (Spring Boot reconecta automáticamente con `spring.datasource.hikari.connection-timeout`).

---

## 3. Failover Manual (si el automático falla)

```bash
aws rds reboot-db-instance \
  --db-instance-identifier <name_prefix>-mysql \
  --force-failover
```

Esperar ~2 minutos y verificar estado:
```bash
aws rds wait db-instance-available \
  --db-instance-identifier <name_prefix>-mysql
```

---

## 4. Restauración desde AWS Backup (RTO ~30 min)

Si la instancia está irrecuperable:

```bash
# 1. Listar recovery points disponibles
aws backup list-recovery-points-by-backup-vault \
  --backup-vault-name <name_prefix>-rds-backup-vault \
  --query 'RecoveryPoints[*].[RecoveryPointArn,CreationDate,Status]'

# 2. Restaurar desde el recovery point más reciente
aws backup start-restore-job \
  --recovery-point-arn <recovery_point_arn> \
  --iam-role-arn arn:aws:iam::<account_id>:role/<name_prefix>-backup-role \
  --metadata '{"DBInstanceIdentifier":"<name_prefix>-mysql-restored","DBSubnetGroupName":"<name_prefix>-rds-subnet-group"}'

# 3. Esperar a que la instancia esté disponible
aws rds wait db-instance-available \
  --db-instance-identifier <name_prefix>-mysql-restored
```

---

## 5. Actualización de Connection String

Si se restauró a una nueva instancia, actualizar el secret en AWS Secrets Manager:

```bash
aws secretsmanager update-secret \
  --secret-id <name_prefix>/rds/master-password \
  --secret-string '{"host":"<new_endpoint>","password":"<password>"}'
```

Reiniciar los pods para que External Secrets Operator sincronice:
```bash
kubectl rollout restart deployment -n linkedin-clone
```
