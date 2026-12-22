package com.astahpromcp.tool.astah.pro.editor;

import com.change_vision.jude.api.inf.editor.*;
import com.change_vision.jude.api.inf.model.*;
import com.change_vision.jude.api.inf.project.ProjectAccessor;
import lombok.extern.slf4j.Slf4j;

import java.util.List;

@Slf4j
public class DiagramEditorSupport {
    
    public enum DiagramEditorType {
        ACTIVITY_DIAGRAM(IActivityDiagram.class, ActivityDiagramEditor.class),
        CLASS_DIAGRAM(IClassDiagram.class, ClassDiagramEditor.class),
        COMMUNICATION_DIAGRAM(ICommunicationDiagram.class, BehaviorDiagramEditor.class),
        COMPONENT_DIAGRAM(IComponentDiagram.class, StructureDiagramEditor.class),
        COMPOSITE_STRUCTURE_DIAGRAM(ICompositeStructureDiagram.class, ClassDiagramEditor.class),  // Note: DO NOT map this to CompositeStructureDiagramEditor, as it does not work as expected.
        DATA_FLOW_DIAGRAM(IDataFlowDiagram.class, BehaviorDiagramEditor.class),
        DEPLOYMENT_DIAGRAM(IDeploymentDiagram.class, StructureDiagramEditor.class),
        ER_DIAGRAM(IERDiagram.class, ERDiagramEditor.class),
        MATRIX_DIAGRAM(IMatrixDiagram.class, DiagramEditor.class),
        MIND_MAP_DIAGRAM(IMindMapDiagram.class, MindmapEditor.class),
        REQUIREMENT_DIAGRAM(IRequirementDiagram.class, RequirementDiagramEditor.class),
        REQUIREMENT_TABLE(IRequirementTable.class, DiagramEditor.class),
        SEQUENCE_DIAGRAM(ISequenceDiagram.class, SequenceDiagramEditor.class),
        STATE_MACHINE_DIAGRAM(IStateMachineDiagram.class, StateMachineDiagramEditor.class),
        TIMING_DIAGRAM(ITimingDiagram.class, BehaviorDiagramEditor.class),
        TRACEABILITY_MAP(ITraceabilityMap.class, MindmapEditor.class),
        USE_CASE_DIAGRAM(IUseCaseDiagram.class, UseCaseDiagramEditor.class);
        
        public final Class<? extends IDiagram> diagramInterface;
        public final Class<? extends DiagramEditor> diagramEditor;
        
        private DiagramEditorType(Class<? extends IDiagram> diagramInterface, Class<? extends DiagramEditor> diagramEditor) {
            this.diagramInterface = diagramInterface;
            this.diagramEditor = diagramEditor;
        }
    }
    
    private final List<DiagramEditor> diagramEditors;
    
    @FunctionalInterface
    private interface EditorGetter {
        DiagramEditor get() throws Exception;
    }
    
    public DiagramEditorSupport(ProjectAccessor projectAccessor) {
        IDiagramEditorFactory f = projectAccessor.getDiagramEditorFactory();
        // An editor missing in this Astah edition (e.g. Astah UML) is left out instead of failing every tool.
        List<EditorGetter> getters = List.of(
                f::getActivityDiagramEditor,
                f::getClassDiagramEditor,
                f::getCompositeStructureDiagramEditor,
                f::getERDiagramEditor,
                f::getMindmapEditor,
                f::getRequirementDiagramEditor,
                f::getSequenceDiagramEditor,
                f::getStateMachineDiagramEditor,
                f::getUseCaseDiagramEditor);
        List<DiagramEditor> editors = new java.util.ArrayList<>();
        for (EditorGetter getter : getters) {
            try {
                editors.add(getter.get());
            } catch (Exception e) {
                log.warn("Diagram editor unavailable in this edition: {}", e.getMessage());
            }
        }
        this.diagramEditors = List.copyOf(editors);
    }
    
    public DiagramEditor getCorrespondingDiagramEditor(IDiagram diagram) {
        log.debug("Get corresponding diagram editor for diagram: {}", diagram.getClass().getName());
        
        // Determine the editor class suitable for the diagram type
        Class<? extends DiagramEditor> requiredEditorClass = null;
        
        // Walk through the supported diagram types in order
        for (DiagramEditorType editorType : DiagramEditorType.values()) {
            // Check whether this diagram is supported by the current editor type
            // Example: when the diagram is a class diagram, IClassDiagram (the diagramInterface of CLASS_DIAGRAM) is assignable from its class
            if (editorType.diagramInterface.isAssignableFrom(diagram.getClass())) {
                requiredEditorClass = editorType.diagramEditor;
                break;
            }
        }
        
        // When the diagram type is not supported
        if (requiredEditorClass == null) {
            String errorMessage = "Unsupported diagram type: " + diagram.getClass().getName();
            throw new RuntimeException(errorMessage);
        }
        
        return findDiagramEditor(requiredEditorClass);
    }
    
    public DiagramEditor getCorrespondingDiagramEditor(IDiagram diagram, IElement element) {
        
        // Note: A composite structure diagram is the one place where the editor depends on what is being drawn.
        if (diagram instanceof ICompositeStructureDiagram && element instanceof IConnector) {
            log.debug("Drawing a connector on a composite structure diagram, which needs its own editor");
            return findDiagramEditor(CompositeStructureDiagramEditor.class);
        }
        
        return getCorrespondingDiagramEditor(diagram);
    }
    
    // The editor that places notes and note anchors on the diagram. The editor of a mind map places neither, but Astah places a note on a mind map with the class diagram editor (the activity diagram editor refuses a mind map).
    public BasicDiagramEditor getNoteEditor(IDiagram diagram) {
        if (getCorrespondingDiagramEditor(diagram) instanceof BasicDiagramEditor basicDiagramEditor) {
            return basicDiagramEditor;
        }
        return (BasicDiagramEditor) findDiagramEditor(ClassDiagramEditor.class);
    }
    
    private DiagramEditor findDiagramEditor(Class<? extends DiagramEditor> requiredEditorClass) {
        // Look for an editor instance that matches
        for (DiagramEditor editor : diagramEditors) {
            // Check whether the editor is an instance of the required editor class
            if (requiredEditorClass.isAssignableFrom(editor.getClass())) {
                log.debug("Found corresponding diagram editor: {}", editor.getClass().getName());
                return editor;
            }
        }
        
        // If no matching editor is found
        String errorMessage = "Corresponding diagram editor not found: " + requiredEditorClass.getName();
        throw new RuntimeException(errorMessage);
    }
}
