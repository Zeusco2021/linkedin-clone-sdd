#!/usr/bin/env bash
# Install all Helm charts for linkedin-clone on EKS
# Usage: ./install.sh [ACCOUNT_ID] [REGION]
set -euo pipefail

ACCOUNT_ID="${1:-ACCOUNT_ID}"
REGION="${2:-us-east-1}"
NAMESPACE_APP="linkedin-clone"
NAMESPACE_MON="monitoring"

echo "==> Adding Helm repos..."
helm repo add fluent        https://fluent.github.io/helm-charts
helm repo add open-telemetry https://open-telemetry.github.io/opentelemetry-helm-charts
helm repo add kedacore      https://kedacore.github.io/charts
helm repo add argo          https://argoproj.github.io/argo-helm
helm repo add external-secrets https://charts.external-secrets.io
helm repo update

echo "==> Applying namespaces..."
kubectl apply -f "$(dirname "$0")/../namespaces/namespaces.yaml"

echo "==> Installing Fluent Bit..."
helm upgrade --install fluent-bit fluent/fluent-bit \
  --namespace "$NAMESPACE_MON" \
  --values "$(dirname "$0")/fluent-bit-values.yaml" \
  --set "serviceAccount.annotations.eks\\.amazonaws\\.com/role-arn=arn:aws:iam::${ACCOUNT_ID}:role/linkedin-clone-fluent-bit" \
  --wait --timeout 5m

echo "==> Installing OpenTelemetry Collector..."
helm upgrade --install otel-collector open-telemetry/opentelemetry-collector \
  --namespace "$NAMESPACE_MON" \
  --values "$(dirname "$0")/otel-collector-values.yaml" \
  --set "serviceAccount.annotations.eks\\.amazonaws\\.com/role-arn=arn:aws:iam::${ACCOUNT_ID}:role/linkedin-clone-otel-collector" \
  --set "config.processors.resource.attributes[0].value=${REGION}" \
  --wait --timeout 5m

echo "==> Installing KEDA..."
helm upgrade --install keda kedacore/keda \
  --namespace keda \
  --create-namespace \
  --values "$(dirname "$0")/keda-values.yaml" \
  --set "serviceAccount.annotations.eks\\.amazonaws\\.com/role-arn=arn:aws:iam::${ACCOUNT_ID}:role/linkedin-clone-keda" \
  --wait --timeout 5m

echo "==> Installing Argo Rollouts..."
helm upgrade --install argo-rollouts argo/argo-rollouts \
  --namespace argo-rollouts \
  --create-namespace \
  --values "$(dirname "$0")/argo-rollouts-values.yaml" \
  --set "serviceAccount.annotations.eks\\.amazonaws\\.com/role-arn=arn:aws:iam::${ACCOUNT_ID}:role/linkedin-clone-argo-rollouts" \
  --wait --timeout 5m

echo "==> Installing External Secrets Operator..."
helm upgrade --install external-secrets external-secrets/external-secrets \
  --namespace external-secrets \
  --create-namespace \
  --values "$(dirname "$0")/external-secrets-values.yaml" \
  --set "serviceAccount.annotations.eks\\.amazonaws\\.com/role-arn=arn:aws:iam::${ACCOUNT_ID}:role/linkedin-clone-external-secrets" \
  --wait --timeout 5m

echo "==> Applying RBAC and ConfigMaps..."
kubectl apply -f "$(dirname "$0")/../rbac/service-accounts.yaml"
kubectl apply -f "$(dirname "$0")/../rbac/roles.yaml"
kubectl apply -f "$(dirname "$0")/../configmaps/common-config.yaml"

echo "==> Applying HPA..."
kubectl apply -f "$(dirname "$0")/../hpa/hpa-all-services.yaml"

echo "==> Applying App Mesh resources..."
kubectl apply -f "$(dirname "$0")/../appmesh/mesh.yaml"
kubectl apply -f "$(dirname "$0")/../appmesh/virtual-nodes.yaml"

echo ""
echo "All Helm charts installed successfully."
echo "Replace ACCOUNT_ID and REGION placeholders in values files before production use."
