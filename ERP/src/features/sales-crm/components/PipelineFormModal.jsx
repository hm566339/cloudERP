import React, { useEffect, useState } from 'react';
import { Modal, FormField, Input, Select, Button } from '../../../components/common';
import { Plus, Trash2, Layers } from 'lucide-react';
import {
  useCreateCrmPipelineMutation,
  useUpdateCrmPipelineMutation,
} from '../../../api/sales-crm/crm.api';

const DEFAULT_STAGES = [
  { stageName: 'Prospecting', stageCategory: 'PROSPECTING', winProbabilityPct: 10, stageOrder: 1 },
  { stageName: 'Qualification', stageCategory: 'QUALIFICATION', winProbabilityPct: 25, stageOrder: 2 },
  { stageName: 'Proposal / Quote', stageCategory: 'PROPOSAL', winProbabilityPct: 50, stageOrder: 3 },
  { stageName: 'Negotiation', stageCategory: 'NEGOTIATION', winProbabilityPct: 75, stageOrder: 4 },
  { stageName: 'Closed Won', stageCategory: 'WON', winProbabilityPct: 100, stageOrder: 5 },
  { stageName: 'Closed Lost', stageCategory: 'LOST', winProbabilityPct: 0, stageOrder: 6 },
];

const normalizeStageForForm = (stg, index) => ({
  id: stg.id || undefined,
  stageName: stg.stageName || '',
  stageCode: stg.stageCode || '',
  stageCategory: stg.stageCategory || stg.category || 'PROSPECTING',
  winProbabilityPct: Number(stg.winProbabilityPct ?? stg.defaultProbability ?? 0),
  stageOrder: stg.stageOrder ?? stg.displayOrder ?? index + 1,
});

export default function PipelineFormModal({
  isOpen,
  onClose,
  companyId,
  pipeline = null,
  onSuccess,
}) {
  const isEditMode = Boolean(pipeline?.id);
  const [pipelineName, setPipelineName] = useState('');
  const [pipelineCode, setPipelineCode] = useState('');
  const [isDefault, setIsDefault] = useState(false);
  const [stages, setStages] = useState(DEFAULT_STAGES);
  const [errorMsg, setErrorMsg] = useState(null);

  const [createPipeline, { isLoading: isCreating }] = useCreateCrmPipelineMutation();
  const [updatePipeline, { isLoading: isUpdating }] = useUpdateCrmPipelineMutation();
  const isLoading = isCreating || isUpdating;

  useEffect(() => {
    if (!isOpen) return;
    setErrorMsg(null);
    if (pipeline) {
      setPipelineName(pipeline.pipelineName || pipeline.name || '');
      setPipelineCode(pipeline.pipelineCode || pipeline.code || '');
      setIsDefault(Boolean(pipeline.isDefault));
      const existingStages = Array.isArray(pipeline.stages) && pipeline.stages.length > 0
        ? pipeline.stages.map(normalizeStageForForm)
        : DEFAULT_STAGES;
      setStages(existingStages);
    } else {
      setPipelineName('');
      setPipelineCode('');
      setIsDefault(false);
      setStages(DEFAULT_STAGES);
    }
  }, [isOpen, pipeline]);

  const handleStageChange = (index, field, value) => {
    const updated = [...stages];
    updated[index] = { ...updated[index], [field]: value };
    setStages(updated);
  };

  const addStage = () => {
    setStages([
      ...stages,
      {
        stageName: 'New Stage',
        stageCategory: 'PROPOSAL',
        winProbabilityPct: 50,
        stageOrder: stages.length + 1,
      },
    ]);
  };

  const removeStage = (index) => {
    if (stages.length <= 2) {
      setErrorMsg('A pipeline requires at least 2 stages.');
      return;
    }
    const updated = stages
      .filter((_, i) => i !== index)
      .map((s, i) => ({ ...s, stageOrder: i + 1 }));
    setStages(updated);
  };

  const handleSubmit = async (e) => {
    e.preventDefault();
    if (!pipelineName.trim()) {
      setErrorMsg('Pipeline name is required.');
      return;
    }

    const payload = {
      pipelineName: pipelineName.trim(),
      pipelineCode: pipelineCode.trim() || pipelineName.trim().toUpperCase().replace(/\s+/g, '_'),
      isDefault,
      stages: stages.map((s, idx) => ({
        id: s.id || undefined,
        stageName: (s.stageName || '').trim(),
        stageCode: s.stageCode || undefined,
        stageCategory: s.stageCategory || 'PROSPECTING',
        winProbabilityPct: Number(s.winProbabilityPct ?? 0),
        stageOrder: idx + 1,
      })),
    };

    try {
      setErrorMsg(null);
      if (isEditMode) {
        await updatePipeline({
          id: pipeline.id,
          companyId,
          data: payload,
        }).unwrap();
      } else {
        await createPipeline({
          companyId,
          data: payload,
        }).unwrap();
      }
      onSuccess?.();
      onClose();
    } catch (err) {
      setErrorMsg(
        err?.data?.message ||
          err.message ||
          `Failed to ${isEditMode ? 'update' : 'create'} sales pipeline.`
      );
    }
  };

  return (
    <Modal
      isOpen={isOpen}
      onClose={onClose}
      title={isEditMode ? 'Edit Sales Pipeline' : 'Create Sales Pipeline'}
      maxWidth="max-w-2xl"
    >
      <form onSubmit={handleSubmit} className="space-y-4">
        {errorMsg && (
          <div className="p-3 bg-rose-50 dark:bg-rose-950/20 border border-rose-200 dark:border-rose-800 rounded-lg text-xs text-rose-700 dark:text-rose-400">
            {errorMsg}
          </div>
        )}

        <div className="grid grid-cols-1 md:grid-cols-2 gap-3">
          <FormField label="Pipeline Name" required>
            <Input
              type="text"
              required
              placeholder="e.g. Enterprise Sales"
              value={pipelineName}
              onChange={(e) => setPipelineName(e.target.value)}
            />
          </FormField>
          <FormField label="Pipeline Code">
            <Input
              type="text"
              placeholder="e.g. ENTERPRISE_B2B"
              value={pipelineCode}
              onChange={(e) => setPipelineCode(e.target.value)}
              className="uppercase"
            />
          </FormField>
        </div>

        <div className="flex items-center gap-2">
          <input
            type="checkbox"
            id="isDefaultPipeline"
            checked={isDefault}
            onChange={(e) => setIsDefault(e.target.checked)}
            className="rounded border-zinc-300 dark:border-[#2A2F3D] text-primary cursor-pointer"
          />
          <label htmlFor="isDefaultPipeline" className="text-xs text-zinc-700 dark:text-[#A0A6B5] cursor-pointer">
            Set as default pipeline for new deals
          </label>
        </div>

        <div>
          <div className="flex items-center justify-between mb-2">
            <label className="text-xs font-semibold text-zinc-700 dark:text-[#E6E8EE] flex items-center gap-1.5">
              <Layers size={14} /> Pipeline Stages ({stages.length})
            </label>
            <button
              type="button"
              onClick={addStage}
              className="text-xs text-primary font-medium hover:underline flex items-center gap-1"
            >
              <Plus size={13} /> Add Stage
            </button>
          </div>

          <div className="space-y-2 max-h-60 overflow-y-auto pr-1">
            {stages.map((stg, idx) => (
              <div
                key={idx}
                className="flex items-center gap-2 p-2 bg-zinc-50 dark:bg-[#161922] border border-zinc-200 dark:border-[#2A2F3D] rounded-lg"
              >
                <span className="text-[11px] font-mono font-bold text-zinc-400 w-5">
                  #{idx + 1}
                </span>
                <div className="flex-1">
                  <Input
                    size="sm"
                    type="text"
                    required
                    placeholder="Stage Name"
                    value={stg.stageName}
                    onChange={(e) => handleStageChange(idx, 'stageName', e.target.value)}
                  />
                </div>
                <div className="w-32">
                  <Select
                    size="sm"
                    value={stg.stageCategory}
                    onChange={(e) => handleStageChange(idx, 'stageCategory', e.target.value)}
                  >
                    <option value="PROSPECTING">Prospecting</option>
                    <option value="QUALIFICATION">Qualification</option>
                    <option value="PROPOSAL">Proposal</option>
                    <option value="NEGOTIATION">Negotiation</option>
                    <option value="WON">Won (100%)</option>
                    <option value="LOST">Lost (0%)</option>
                  </Select>
                </div>
                <div className="flex items-center gap-1 w-20">
                  <Input
                    size="sm"
                    type="number"
                    min="0"
                    max="100"
                    value={stg.winProbabilityPct}
                    onChange={(e) => handleStageChange(idx, 'winProbabilityPct', Number(e.target.value))}
                    className="text-center"
                  />
                  <span className="text-xs text-zinc-500">%</span>
                </div>
                <button
                  type="button"
                  onClick={() => removeStage(idx)}
                  className="p-1.5 text-zinc-400 hover:text-rose-500 transition-colors"
                  title="Remove stage"
                >
                  <Trash2 size={14} />
                </button>
              </div>
            ))}
          </div>
        </div>

        <div className="flex items-center justify-end gap-2 pt-3 border-t border-zinc-100 dark:border-[#2A2F3D]">
          <Button
            type="button"
            variant="secondary"
            size="sm"
            onClick={onClose}
          >
            Cancel
          </Button>
          <Button
            type="submit"
            variant="primary"
            size="sm"
            loading={isLoading}
          >
            Save Pipeline
          </Button>
        </div>
      </form>
    </Modal>
  );
}

