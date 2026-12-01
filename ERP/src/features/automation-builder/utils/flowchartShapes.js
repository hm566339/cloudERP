/**
 * @fileoverview Classic ISO/ANSI flowchart shape metadata and SVG geometry specs
 * for Automation Studio canvas nodes.
 *
 * Every shape fits within a uniform 280px layout width so vertical Auto-Layout
 * lines stay centered with 0px horizontal jog and handles sit flush on borders.
 */

export const FLOWCHART_SHAPES = Object.freeze({
  TERMINATOR: 'terminator', // Pill / Stadium oval for Start Triggers
  DECISION: 'decision',     // Rhombus / Diamond for If/Else Branch
  DATA: 'data',             // Parallelogram for Data Transform (Set Variables)
  DELAY: 'delay',           // Classic D-shape for Delay / Wait
  DOCUMENT: 'document',     // Wavy-bottom Document for Email Notification
  CONNECTOR: 'connector',   // Angled Hexagon for External HTTP Connector
  PROCESS: 'process',       // Crisp Rectangle for ERP Actions
});

export function getFlowchartShapeForNode(nodeType, isTrigger = false) {
  if (isTrigger || String(nodeType || '').startsWith('trigger:')) {
    return FLOWCHART_SHAPES.TERMINATOR;
  }
  switch (nodeType) {
    case 'condition:if':
      return FLOWCHART_SHAPES.DECISION;
    case 'transform:set':
      return FLOWCHART_SHAPES.DATA;
    case 'flow:delay':
      return FLOWCHART_SHAPES.DELAY;
    case 'connector:email':
      return FLOWCHART_SHAPES.DOCUMENT;
    case 'connector:http':
      return FLOWCHART_SHAPES.CONNECTOR;
    default:
      return FLOWCHART_SHAPES.PROCESS;
  }
}

export function getFlowchartShapeLabel(shape) {
  switch (shape) {
    case FLOWCHART_SHAPES.TERMINATOR:
      return 'START TRIGGER';
    case FLOWCHART_SHAPES.DECISION:
      return 'DECISION';
    case FLOWCHART_SHAPES.DATA:
      return 'DATA';
    case FLOWCHART_SHAPES.DELAY:
      return 'DELAY';
    case FLOWCHART_SHAPES.DOCUMENT:
      return 'DOCUMENT';
    case FLOWCHART_SHAPES.CONNECTOR:
      return 'CONNECTOR';
    case FLOWCHART_SHAPES.PROCESS:
    default:
      return 'PROCESS';
  }
}
