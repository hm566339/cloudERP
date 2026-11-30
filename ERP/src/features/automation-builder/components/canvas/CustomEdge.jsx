import React, { memo } from 'react';
import { BaseEdge, EdgeLabelRenderer, getSmoothStepPath, MarkerType } from '@xyflow/react';

function CustomEdge({
  id,
  sourceX,
  sourceY,
  targetX,
  targetY,
  sourcePosition,
  targetPosition,
  data,
  markerEnd,
  style = {},
  selected,
}) {
  const [edgePath, labelX, labelY] = getSmoothStepPath({
    sourceX,
    sourceY,
    sourcePosition,
    targetX,
    targetY,
    targetPosition,
    borderRadius: 8,
  });

  const sourcePort = data?.sourcePort || 'default';
  const isTrue = sourcePort === 'true';
  const isFalse = sourcePort === 'false';

  const strokeColor = isTrue ? '#10b981' : isFalse ? '#ef4444' : selected ? '#6366f1' : '#94a3b8';

  // Ensure directional closed arrowhead at the target end of every edge
  const finalMarkerEnd =
    typeof markerEnd === 'object' && markerEnd !== null
      ? { ...markerEnd, color: markerEnd.color || strokeColor }
      : {
          type: MarkerType.ArrowClosed,
          width: 16,
          height: 16,
          color: strokeColor,
        };

  return (
    <>
      <BaseEdge
        id={id}
        path={edgePath}
        markerEnd={finalMarkerEnd}
        style={{
          ...style,
          stroke: strokeColor,
          strokeWidth: selected ? 2.5 : 2,
        }}
      />
      {(isTrue || isFalse) && (
        <EdgeLabelRenderer>
          <div
            style={{
              position: 'absolute',
              transform: `translate(-50%, -50%) translate(${labelX}px,${labelY}px)`,
              pointerEvents: 'all',
            }}
            className="nodrag nopan"
          >
            <span
              className={`px-1.5 py-0.5 text-[9px] font-bold rounded shadow-xs uppercase border ${
                isTrue
                  ? 'bg-emerald-50 text-emerald-700 border-emerald-300 dark:bg-emerald-950/80 dark:text-emerald-300 dark:border-emerald-800'
                  : 'bg-rose-50 text-rose-700 border-rose-300 dark:bg-rose-950/80 dark:text-rose-300 dark:border-rose-800'
              }`}
            >
              {isTrue ? 'True' : 'False'}
            </span>
          </div>
        </EdgeLabelRenderer>
      )}
    </>
  );
}

export default memo(CustomEdge);
