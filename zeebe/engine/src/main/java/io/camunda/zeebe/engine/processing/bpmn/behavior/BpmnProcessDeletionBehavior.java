/*
 * Copyright Camunda Services GmbH and/or licensed to Camunda Services GmbH under
 * one or more contributor license agreements. See the NOTICE file distributed
 * with this work for additional information regarding copyright ownership.
 * Licensed under the Camunda License 1.0. You may not use this file
 * except in compliance with the Camunda License 1.0.
 */
package io.camunda.zeebe.engine.processing.bpmn.behavior;

import io.camunda.zeebe.engine.processing.bpmn.BpmnElementContext;
import io.camunda.zeebe.engine.processing.streamprocessor.writers.StateWriter;
import io.camunda.zeebe.engine.processing.streamprocessor.writers.TypedCommandWriter;
import io.camunda.zeebe.engine.state.deployment.PersistedProcess.PersistedProcessState;
import io.camunda.zeebe.engine.state.immutable.BannedInstanceState;
import io.camunda.zeebe.engine.state.immutable.ElementInstanceState;
import io.camunda.zeebe.engine.state.immutable.ProcessState;
import io.camunda.zeebe.protocol.impl.record.value.deployment.ProcessRecord;
import io.camunda.zeebe.protocol.record.intent.ProcessInstanceIntent;
import io.camunda.zeebe.protocol.record.intent.ProcessIntent;
import io.camunda.zeebe.stream.api.state.KeyGenerator;

/**
<<<<<<< HEAD
 * Finalizes local deletion of a {@link PersistedProcessState#DRAINING} definition once its last
 * active instance completes or terminates. Banned instances are excluded from the active-instance
 * check, as they never complete or terminate.
=======
 * Finalizes local deletion of {@link PersistedProcessState#DRAINING} definitions. A definition is
 * finalized either when
 *
 * <ul>
 *   <li>its last active instance completes or terminates ({@link #finalizeDeletionIfDraining})
 *   <li>the last instance is migrated away
 *   <li>for a definition inherited by a freshly bootstrapped partition that holds none of its
 *       instances, when that partition finishes bootstrapping ({@link
 *       #finalizeDrainingDefinitionsWithoutLocalInstances})
 * </ul>
 *
 * <p>Banned instances are excluded from the active-instance check, as they never complete or
 * terminate.
>>>>>>> 123ac018 (refactor: centralize draining-deletion finalization in BpmnProcessDeletionBehavior)
 */
public final class BpmnProcessDeletionBehavior {

  private final ProcessState processState;
  private final ElementInstanceState elementInstanceState;
  private final BannedInstanceState bannedInstanceState;
  private final TypedCommandWriter commandWriter;
  private final KeyGenerator keyGenerator;
  private final StateWriter stateWriter;

  public BpmnProcessDeletionBehavior(
      final ProcessState processState,
      final ElementInstanceState elementInstanceState,
      final BannedInstanceState bannedInstanceState,
      final TypedCommandWriter commandWriter,
      final StateWriter stateWriter,
      final KeyGenerator keyGenerator) {
    this.processState = processState;
    this.elementInstanceState = elementInstanceState;
    this.bannedInstanceState = bannedInstanceState;
    this.commandWriter = commandWriter;
    this.stateWriter = stateWriter;
    this.keyGenerator = keyGenerator;
  }

  /**
   * Reports that this partition has finished draining the completed/terminated instance's process
   * definition, if it is draining and no active instances remain. No-op otherwise.
   */
  public void finalizeDeletionIfDraining(final BpmnElementContext context) {
    final var intent = context.getIntent();
    if (intent != ProcessInstanceIntent.ELEMENT_COMPLETED
        && intent != ProcessInstanceIntent.ELEMENT_TERMINATED) {
      // only a completed or terminated instance frees the definition to drain
      return;
    }

    finalizeDeletionIfDraining(context.getProcessDefinitionKey(), context.getTenantId());
  }

  public void finalizeDeletionIfDraining(final long processDefinitionKey, final String tenantId) {
    final var process = processState.getProcessByKeyAndTenant(processDefinitionKey, tenantId);
    if (process == null || process.getState() != PersistedProcessState.DRAINING) {
      return;
    }

    final var bannedInstances = bannedInstanceState.getBannedProcessInstanceKeys();
    if (elementInstanceState.hasActiveProcessInstances(process.getKey(), bannedInstances)) {
      // the definition is still draining; other instances are still running
      return;
    }

    final var processRecord =
        new ProcessRecord()
            .setBpmnProcessId(process.getBpmnProcessId())
            .setVersion(process.getVersion())
            .setVersionTag(process.getVersionTag())
            .setKey(process.getKey())
            .setResourceName(process.getResourceName())
            .setTenantId(process.getTenantId())
            .setDeploymentKey(process.getDeploymentKey())
            .setDeleteHistory(process.isDeleteHistory());
    finalizeDeletion(processRecord);
    processDefinitionMetrics.processDefinitionDrainFinalized();
  }

  public void finalizeDeletion(final ProcessRecord processRecord) {
    // the locally-minted key identifies the reporting partition to ProcessDeleteCompleteProcessor
    final long key = keyGenerator.nextKey();
    stateWriter.appendFollowUpEvent(key, ProcessIntent.DELETING, processRecord);
<<<<<<< HEAD
    stateWriter.appendFollowUpEvent(key, ProcessIntent.DELETED, processRecord);
    commandWriter.appendFollowUpCommand(key, ProcessIntent.DELETE_COMPLETE, processRecord);
=======
    deleteAgentDefinitions(processRecord.getKey());
    stateWriter.appendFollowUpEvent(key, ProcessIntent.DELETED, processRecord);
    commandWriter.appendFollowUpCommand(key, ProcessIntent.DELETE_COMPLETE, processRecord);
  }

  /**
   * Emits {@code AgentDefinition:DELETED} for each agent definition owned by {@code
   * processDefinitionKey}, so that none is left referencing an already-deleted process, even
   * momentarily on the record stream.
   */
  private void deleteAgentDefinitions(final long processDefinitionKey) {
    agentDefinitionState.forEachAgentDefinitionKey(
        processDefinitionKey,
        agentDefinitionKey ->
            stateWriter.appendFollowUpEvent(
                agentDefinitionKey,
                AgentDefinitionIntent.DELETED,
                agentDefinitionState.getAgentDefinition(agentDefinitionKey)));
>>>>>>> 123ac018 (refactor: centralize draining-deletion finalization in BpmnProcessDeletionBehavior)
  }
}
