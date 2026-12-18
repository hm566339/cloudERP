import React, { memo } from 'react';
import { BaseEdge, EdgeLabelRenderer, getSmoothStepPath, Position, useReactFlow } from '@xyflow/react';
import { X } from 'lucide-react';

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

  const { deleteElements } = useReactFlow();
  const sourcePort = data?.sourcePort || 'default';
  const isTrue = sourcePort === 'true';
  const isFalse = sourcePort === 'false';

  // Crisp flowchart line colors: visible on both light and dark canvases
  const strokeColor = isTrue ? '#10b981' : isFalse ? '#ef4444' : selected ? '#6366f1' : '#94a3b8';

  const handleRemoveEdge = (e) => {
    e.stopPropagation();
    deleteElements({ edges: [{ id }] });
  };

  // Explicit SVG Flowchart Arrowhead polygon points based on entry direction
  const getArrowPoints = () => {
    const arrowLength = 9;
    const arrowWidth = 5;

    switch (targetPosition) {
      case Position.Top:
        // Arrow points downward into top border
        return `${targetX},${targetY} ${targetX - arrowWidth},${targetY - arrowLength} ${targetX},${targetY - arrowLength + 2} ${targetX + arrowWidth},${targetY - arrowLength}`;
      case Position.Bottom:
        // Arrow points upward into bottom border
        return `${targetX},${targetY} ${targetX - arrowWidth},${targetY + arrowLength} ${targetX},${targetY + arrowLength - 2} ${targetX + arrowWidth},${targetY + arrowLength}`;
      case Position.Left:
        // Arrow points rightward into left border
        return `${targetX},${targetY} ${targetX - arrowLength},${targetY - arrowWidth} ${targetX - arrowLength + 2},${targetY} ${targetX - arrowLength},${targetY + arrowWidth}`;
      case Position.Right:
        // Arrow points leftward into right border
        return `${targetX},${targetY} ${targetX + arrowLength},${targetY - arrowWidth} ${targetX + arrowLength - 2},${targetY} ${targetX + arrowLength},${targetY + arrowWidth}`;
      default:
        return `${targetX},${targetY} ${targetX - arrowWidth},${targetY - arrowLength} ${targetX},${targetY - arrowLength + 2} ${targetX + arrowWidth},${targetY - arrowLength}`;
    }
  };

  return (
    <>
      <BaseEdge
        id={id}
        path={edgePath}
        markerEnd={markerEnd}
        style={{
          ...style,
          stroke: strokeColor,
          strokeWidth: selected ? 2.5 : 2,
        }}
      />

      {/* Crisp In-SVG Directional Arrowhead */}
      <polygon
        points={getArrowPoints()}
        fill={strokeColor}
        className="pointer-events-none transition-colors duration-150"
      />

      {/* Edge Midpoint Controls: Branch Badge + Quick Remove Edge Button */}
      <EdgeLabelRenderer>
        <div
          style={{
            position: 'absolute',
            transform: `translate(-50%, -50%) translate(${labelX}px,${labelY}px)`,
            pointerEvents: 'all',
          }}
          className="nodrag nopan group flex items-center gap-1"
        >
          {(isTrue || isFalse) && (
            <span
              className={`px-2 py-0.5 text-[10px] font-extrabold rounded-full shadow-xs uppercase border tracking-wider ${
                isTrue
                  ? 'bg-emerald-50 text-emerald-800 border-emerald-300 dark:bg-emerald-950 dark:text-emerald-300 dark:border-emerald-800'
                  : 'bg-rose-50 text-rose-800 border-rose-300 dark:bg-rose-950 dark:text-rose-300 dark:border-rose-800'
              }`}
            >
              {isTrue ? 'True' : 'False'}
            </span>
          )}
          <button
            type="button"
            onClick={handleRemoveEdge}
            title="Remove connection"
            aria-label="Remove connection"
            className={`w-4 h-4 rounded-full flex items-center justify-center bg-white dark:bg-slate-800 border border-slate-300 dark:border-slate-600 text-slate-500 hover:text-rose-600 hover:border-rose-400 hover:bg-rose-50 dark:hover:bg-rose-950 shadow-xs transition-colors ${
              selected ? 'opacity-100' : 'opacity-65 hover:opacity-100'
            }`}
          >
            <X className="w-2.5 h-2.5" />
          </button>
        </div>
      </EdgeLabelRenderer>
    </>
  );
}

export default memo(CustomEdge);
