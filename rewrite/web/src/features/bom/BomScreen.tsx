import { ProductionScreen } from '../production/ProductionScreen';

export function BomScreen({ entityId }: { entityId?: string }) {
  return <ProductionScreen entityId={entityId} initialTab="bom" />;
}
