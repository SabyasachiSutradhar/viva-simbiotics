/* Copyright (C) 2016-2017  Jonathan Naylor
School of Computing Science, Newcastle University

This file is part of the Simbiotics simulation platform.

This program is free software: you can redistribute it and/or modify it
under the terms of the GNU General Public License as published by
the Free Software Foundation, either version 3 of the License, or
(at your option) any later version.

This program is distributed in the hope that it will be useful, but
WITHOUT ANY WARRANTY; without even the implied warranty of MERCHANTABILITY or
FITNESS FOR A PARTICULAR PURPOSE. See the GNU General Public License for
more details: http://www.gnu.org/licenses/gpl.html */

package simbiotics.core.engine;

import com.owlike.genson.Genson;
import cx3dp.utilities.HashT;
import simbiotics.core.objects.BindingSite;
import simbiotics.library.agents.EPSParticle;
import simbiotics.core.boundaries.BoundaryCondition;
import simbiotics.core.boundaries.BoundaryData;
import simbiotics.core.boundaries.EnvironmentInterface;
import simbiotics.library.behaviour.reporter.BooleanReporter;
import simbiotics.library.chemistry.Chemical;
import simbiotics.library.chemistry.ChemicalPool;
import simbiotics.library.chemistry.ChemicalSink;
import simbiotics.library.chemistry.ChemicalSource;
import simbiotics.core.model.Model;
import simbiotics.core.model.SelfComposingModel;
import simbiotics.library.exporters.cell_sampler.CellChemicalExporter;
import simbiotics.visualisation.graphics.drawers.*;
import simbiotics.library.behaviour.death.PressureDeath;
import simbiotics.library.behaviour.gene_transfer.Conjugation;
import simbiotics.library.behaviour.general.CellularTrigger;
import simbiotics.library.behaviour.general.PeriodicAction;
import simbiotics.library.behaviour.grn.systems.BooleanGRN;
import simbiotics.library.behaviour.grn.systems.DifferentialGRNexp4j;
import simbiotics.library.behaviour.metabolism.GillespieReactions;
import simbiotics.library.behaviour.metabolism.reaction.KineticReaction;
import simbiotics.library.behaviour.metabolism.reaction.kinetic_factors.InhibitingKinetic;
import simbiotics.library.behaviour.metabolism.reaction.kinetic_factors.Kinetic;
import simbiotics.library.behaviour.metabolism.reaction.kinetic_factors.MonodKinetic;
import simbiotics.library.behaviour.motility.RunTumble;
import simbiotics.library.behaviour.reporter.Reporter;
import simbiotics.library.devices.chemicals.grid_samples.*;
import simbiotics.library.exporters.cell_sampler.CellOrientationExporter;
import simbiotics.library.exporters.imaging.GeometryImageExporter;
import simbiotics.library.links.basic.*;
import simbiotics.library.links.triggers.actions.*;
import simbiotics.library.links.triggers.base.Action;
import simbiotics.library.links.triggers.base.Condition;
import simbiotics.library.links.triggers.conditions.*;
import simbiotics.library.boundaries.NoReturnBoundary;
import simbiotics.library.properties.AdhesiveProperty;
import simbiotics.library.schedules.data_collection.SaveAndExit;
import simbiotics.library.schedules.pipette.PipetteEvent;
import simbiotics.library.structures.*;
import simbiotics.library.world.World2D;
import simbiotics.library.world.World3D;
import simbiotics.utils.annotations.DomainBinding;
import simbiotics.utils.annotations.IsStructure;
import simbiotics.utils.annotations.ModelDomain;
import simbiotics.utils.annotations.TypeBinding;
import simbiotics.utils.json.JSONPipe;
import simbiotics.utils.logic.network.BooleanRule;
import simbiotics.core.objects.PhysicalForce;
import simbiotics.library.interactions.SpecificInteraction;
import simbiotics.plugs.base.Geometry;
import simbiotics.core.objects.PhysicalNode;
import simbiotics.core.solvers.CollisionSolver;
import simbiotics.core.solvers.DiffusionSolver;
import simbiotics.core.solvers.PhysicsSolver;
import simbiotics.library.agents.Cell;
import simbiotics.plugs.base.*;
import simbiotics.plugs.interfaces.*;
import simbiotics.core.scheduler.MultiThreadScheduler;
import simbiotics.plugs.base.Agent;
import simbiotics.examples.*;
import simbiotics.library.behaviour.membrane.*;
import simbiotics.library.behaviour.motility.Chemotaxis;
import simbiotics.library.behaviour.sbml.SBMLModule;
import simbiotics.library.morphologies.BacillusMorphology;
import simbiotics.library.morphologies.CoccusMorphology;
import simbiotics.library.devices.bactostat.Bactostat;
import simbiotics.library.devices.chemostat.Chemostat;
import simbiotics.library.devices.video.Camera;
import simbiotics.library.exporters.sampler.Sampler;
import simbiotics.library.exporters.sampler.samples.*;
import simbiotics.library.initial_conditions.*;
import simbiotics.library.loader.parsers.JSONBuffer;
import simbiotics.library.schedules.camera.CameraPan;
import simbiotics.library.schedules.camera.CameraRotate;
import simbiotics.library.schedules.data_collection.ExportPeriodically;
import simbiotics.library.behaviour.aggregation.CellAdhesion;
import simbiotics.library.behaviour.eps.EPSProduction;
import simbiotics.library.behaviour.metabolism.ConstantGrowth;
import simbiotics.library.behaviour.metabolism.Mitosis;
import simbiotics.library.behaviour.motility.RandomWalk;
import simbiotics.library.exporters.chemicals.MicrosensorExporter;
import simbiotics.library.exporters.performance_monitoring.TimersExporter;
import simbiotics.library.geometry.Sphere;
import simbiotics.library.links.complex.SurfaceSensor;
import simbiotics.library.boundaries.CyclicalBoundary;
import simbiotics.library.boundaries.SolidBoundary;
import simbiotics.library.physics.forces.*;
import simbiotics.utils.files.FileManager;
import simbiotics.utils.logic.network.BooleanNetwork;
import simbiotics.utils.logic.network.BooleanNetworkNode;
import simbiotics.plugs.interfaces.iNetwork;
import simbiotics.plugs.interfaces.iTrigger;

import java.io.BufferedWriter;
import java.io.File;
import java.io.FileWriter;
import java.lang.reflect.Field;
import java.util.*;

/**
 * Created by jonny on 04/11/15.
 */
public class Library {
    public static void main(String[] args){
        //loadDefault();
        Constants.loadDefault();

        System.out.println("Simbiotics Library: loading the public library");
        loadPublic();

        System.out.println("Simbiotics Library: exporting the library to [ src/simbiotics_library.json ]");
        exportAllToFile("system/simbiotics_library.json");

        System.out.println("Simbiotics Library: exporting all module field types [ src/module_types.json ]");
        exportAllTypes("system/module_types.json");

        exportArray("system/valid_relations", valid_relations);
        exportArray("system/valid_operators", valid_operators);
        exportArray("system/valid_transitions", valid_transitions);
        exportArray("system/static_properties", static_properties);
        exportValidModules("system/valid_modules");
        exportMap("system/domain_bindings", domain_bindings);
        exportMap("system/type_bindings", type_bindings);
        exportMap("system/structure_bindings", structure_bindings);
        exportMap("system/domain_id_bindings", domain_id_bindings);

        System.out.println("Simbiotics Library: ...exiting");
    }

    private static void exportMap(String file_name, HashMap<String, String> map){
        System.out.println("Simbiotics: exporting valid modules [ " + file_name + " ]");
        BufferedWriter writer = null;
        try {
            File file = new File(file_name);
            writer = new BufferedWriter(new FileWriter(file));

            // get the names of all model domain fields
            for(Map.Entry<String, String> domain_binding : map.entrySet()){
                writer.write(domain_binding.getKey() + " -> " + domain_binding.getValue());
                writer.newLine();
            }
        }catch(Exception e){
            e.printStackTrace();
        }finally{
            try {
                writer.close();
            }catch(Exception e){}
        }

    }

    private static void exportValidModules(String file_name){
        System.out.println("Simbiotics: exporting valid modules [ " + file_name + " ]");
        BufferedWriter writer = null;
        try {
            File file = new File(file_name);
            writer = new BufferedWriter(new FileWriter(file));

            ArrayList<String> the_array = new ArrayList<>();

            // get the names of all model domain fields
            for(Field field : Library.class.getFields())
                if(field.isAnnotationPresent(ModelDomain.class))
                    if(!the_array.contains(field.getName()))
                        the_array.add(field.getName());

            // get all the names of substructures, such as fluxes
            for(String structure_id : sub_model_domains)
                if(!the_array.contains(structure_id))
                    the_array.add(structure_id);

            for(String operator : the_array){
                writer.write(operator);
                writer.newLine();
            }
        }catch(Exception e){
            e.printStackTrace();
        }finally{
            try {
                writer.close();
            }catch(Exception e){}
        }
    }

    public static void exportArray(String file_name, ArrayList<String> the_array){
        System.out.println("Simbiotics: exporting implicit bindings [ "+file_name+" ]");
        BufferedWriter writer = null;
        try {
            File file = new File(file_name);
            writer = new BufferedWriter(new FileWriter(file));

            for(String operator : the_array){
                writer.write(operator);
                writer.newLine();
            }
        }catch(Exception e){
            e.printStackTrace();
        }finally{
            try {
                writer.close();
            }catch(Exception e){}
        }
    }

    public static void exportAllTypes(String destination_file){

        ArrayList library_data = new ArrayList<>();

        // loop through all the maps in the library
        for(Field field : Library.class.getDeclaredFields()){
            try{
                exportFieldTypes(field, library_data);
            }catch(IllegalAccessException e){
                e.printStackTrace();
            }
        }

        exportObjectTypes(new SimbioticsConfig(), library_data);

        JSONBuffer buffer = new JSONBuffer();
        buffer.id = "simbiotics_module_types";
        buffer.data = library_data;
        String json_data = new Genson().serialize(buffer);
        FileManager.exportJSON(destination_file, json_data);
    }

    public static void exportFieldTypes(Field field, ArrayList library_data) throws IllegalAccessException{
        Object data = field.get(null);

        if(data instanceof HashMap){
            HashMap<String, Object> data_map = (HashMap) data;
            ArrayList<String> keys = new ArrayList(data_map.keySet());

            // loop through all the entries in the map
            for(String key : keys)
                exportObjectTypes(data_map.get(key), library_data);

        }
    }

    public static void exportObjectTypes(Object object, ArrayList library_data){
        for(Field field : object.getClass().getFields()){
            String field_id = field.getName();
            String field_type = field.getType().getSimpleName();

            HashMap data = new HashMap();
            data.put("id", field_id);
            data.put("data", field_type);
            library_data.add(data);

            extractFieldBindingCriteria(field);
        }
    }

    public static void exportAllToFile(String destination_file){

        ArrayList library_data = new ArrayList<>();

        // loop through all the maps in the library
        for (Field field : Library.class.getDeclaredFields()){

            // by default export each module in the map as a template, and dont sort it
            boolean export_template = true;
            boolean sort = false;

            // set exporter to sort example models, and not to save them as a module template
            String field_name = field.getName();
            if(field_name.equals("example_models")){
                sort = true;
                export_template = false;
            }
            if(field_name.equals("walkthroughs")){
                sort = true;
                export_template = true;
            }
            // export the map
            try{
                exportField(field, library_data, export_template, sort);
            }catch(IllegalAccessException e){
                e.printStackTrace();
            }
        }

        JSONBuffer buffer = new JSONBuffer();
        buffer.id = "simbiotics_library";
        buffer.data = library_data;
        String json_data = new Genson().serialize(buffer);
        FileManager.exportJSON(destination_file, json_data);
    }

    private static void extractFieldBindingCriteria(Field field){
        if(field.isAnnotationPresent(DomainBinding.class)){
            String target = field.getAnnotation(DomainBinding.class).target();
            if(!domain_bindings.containsKey(target)){
                System.out.println("TARGET: " + target);
                System.out.println("FIELD: " + field.getName());
                System.out.println("---");
                domain_bindings.put(field.getName(), target);
            }
        }

        if(field.isAnnotationPresent(TypeBinding.class)){
            String target = field.getAnnotation(TypeBinding.class).type();
            if(!type_bindings.containsKey(target))
                type_bindings.put(field.getName(), target);
        }

        if(field.isAnnotationPresent(IsStructure.class)){
            if(!sub_model_domains.contains(field.getName()))
                sub_model_domains.add(field.getName());
        }
    }


    public static void exportField(Field field, ArrayList library_data, boolean export_template, boolean sort) throws IllegalAccessException{
        ArrayList field_list = new ArrayList();

        Object data = field.get(null);

        if(data instanceof HashMap){
            HashMap<String, Object> data_map = (HashMap) data;

            ArrayList<String> keys = new ArrayList(data_map.keySet());

            // sort them first
            if(sort){
                ArrayList<Integer> ids = new ArrayList<>();
                for(String key : keys)
                    ids.add(Integer.valueOf(key.split("_")[0]));
                Collections.sort(ids);

                keys = new ArrayList<>();
                for(Integer id : ids)
                    keys.add(getExampleModelNameWithId(id, data_map));

            }

            // loop through all the entries in the map
            for(String key : keys){
                String an_id = key;
                Object an_obj = data_map.get(key);

                // if not exporting a template, export it as its ID mapped to its java class name (for exporting things like example models)
                if(!export_template){
                    HashMap the_data = new HashMap();
                    the_data.put("id", an_id);
                    the_data.put("data", an_obj == null ? "None" : an_obj.getClass().getSimpleName());
                    field_list.add(the_data);
                    continue;
                }

                Object key_data = an_obj == null ? "None" : an_obj.getClass().getSimpleName();
                HashMap the_key = new HashMap();
                the_key.put("id", "key");
                the_key.put("data", key_data);

                Object template_data = null;
                try{
                    template_data = an_obj == null ? "None" : JSONPipe.getJSONData(an_obj);
                }catch(Exception e){ e.printStackTrace(); }
                HashMap the_template = new HashMap();
                the_template.put("id", "template");
                the_template.put("data", template_data);

                ArrayList inner_data = new ArrayList();
                inner_data.add(the_key);
                inner_data.add(the_template);

                HashMap the_data = new HashMap();
                the_data.put("id", an_id);
                the_data.put("data", inner_data);
                field_list.add(the_data);


            }
        }

        HashMap field_data = new HashMap();
        field_data.put("id", field.getName());
        field_data.put("data", field_list);
        library_data.add(field_data);
    }

    public static String getExampleModelNameWithId(Integer id, HashMap<String, Object> map){
        for(String model_name : map.keySet())
            if(model_name.split("_")[0].equals(String.valueOf(id)))
                return model_name;
        return null;
    }

    public void exportData(){

    }


    /**************************************************/
    /***    ...                                     ***/
    /**************************************************/

    public static HashMap<String, String> type_map = new HashMap<>();
    public static HashMap<String, String> id_map = new HashMap<>();
    public static HashMap<String, Object> structures = new HashMap<>();
    public static HashMap<String, Model> example_models = new HashMap<>();
    public static HashMap<String, String> example_benches = new HashMap<>();
    public static HashMap<String, String> walkthroughs = new HashMap<>();
    public static HashMap<String, iChemicalInterface> chemical_interfaces = new HashMap<>();
    public static HashMap<String, PhysicsSolver> physical_systems_map = new HashMap<>();
    public static HashMap<String, CollisionSolver> collision_systems_map = new HashMap<>();
    public static HashMap<String, DiffusionSolver> diffusion_systems_map = new HashMap<>();
    public static HashMap<String, Agent> agents = new HashMap<>();
    public static HashMap<String, PhysicalNode> node_map = new HashMap<>();
    public static HashMap<String, Geometry> geometries = new HashMap<>();
    public static HashT<String, iTrigger> trigger_map = new HashT<>();
    public static HashT<String, iNetwork> network_map = new HashT<>();
    public static HashT<String, iTransportMechanism> membrane_transport = new HashT<>();
    public static HashT<String, iScheduler> scheduler_map = new HashT<>();


    /**************************************************/
    /***    ...                                     ***/
    /**************************************************/

    public static ArrayList<String> static_properties;
    public static ArrayList<String> valid_relations = new ArrayList<>();
    public static ArrayList<String> valid_operators = new ArrayList<>();
    public static ArrayList<String> valid_transitions = new ArrayList<>();
    public static ArrayList<String> types = new ArrayList<>();
    public static ArrayList<String> sub_model_domains = new ArrayList<>();
    public static HashMap<String, String> domain_bindings = new HashMap<>();
    public static HashMap<String, String> type_bindings = new HashMap<>();
    public static HashMap<String, String> structure_bindings = new HashMap<>();
    public static HashMap<String, String> domain_id_bindings = new HashMap<>();
    public static HashMap<String, Class> model_types;

    public static String examples_directory = "examples/models/";


    /**************************************************/
    /***    Modelling domains                       ***/
    /**************************************************/

    @ModelDomain
    public static HashMap<String, iSample> samples = new HashMap<>();

    @ModelDomain
    public static HashMap<String, iGridSample> grid_samples = new HashMap<>();

    @ModelDomain
    public static HashMap<String, iKineticFactor> kinetic_factors = new HashMap<>();

    @ModelDomain
    public static HashMap<String, iBehaviour> behaviours = new HashMap<>();

    @ModelDomain
    public static HashMap<String, PhysicalForce> forces = new HashMap<>();

    @ModelDomain
    public static HashMap<String, iInitialCondition> initial_conditions = new HashMap<>();

    @ModelDomain
    public static HashMap<String, iMorphology> morphologies = new HashMap<>();

    @ModelDomain
    public static HashMap<String, iSpeciesTemplate> species = new HashMap<>();

    @ModelDomain
    public static HashT<String, Double> constants = new HashT<>();

    @ModelDomain
    public static HashMap<String, iWorldTemplate> world = new HashMap<>();

    @ModelDomain
    public static HashT<String, iInteraction> interactions = new HashT<>();

    @ModelDomain
    public static HashT<String, iInteractionMechanism> interaction_mechanisms = new HashT<>();

    @ModelDomain
    public static HashT<String, Exporter> exporters = new HashT<>();

    @ModelDomain
    public static HashT<String, Device> devices = new HashT<>();

    @ModelDomain
    public static HashT<String, iLink> links = new HashT<>();

    @ModelDomain
    public static HashT<String, iState> states = new HashT<>();

    @ModelDomain
    public static HashT<String, iSurfaceProperty> surface_properties = new HashT<>();

    @ModelDomain
    public static HashT<String, BoundaryCondition> boundaries = new HashT<>();

    @ModelDomain
    public static HashT<String, iSchedule> schedules = new HashT<>();

    @ModelDomain
    public static HashT<String, Chemical> chemicals = new HashT<>();

    @ModelDomain
    public static HashT<String, Condition> conditions = new HashT<>();

    @ModelDomain
    public static HashT<String, Action> actions = new HashT<>();

    @ModelDomain
    public static HashT<String, Drawer> drawers = new HashT<>();


    public static void loadPublic(){
        model_types = new HashMap<>();
        model_types.put("model", Model.class);
        model_types.put("self_composing", SelfComposingModel.class);

        static_properties = new ArrayList<>();
        static_properties.add("age");
        static_properties.add("interactions");
        static_properties.add("mass");
        static_properties.add("volume");
        static_properties.add("pressure");
        static_properties.add("touched_surface");
        static_properties.add("neighbours");
        static_properties.add("world_time");
        static_properties.add("time");
        static_properties.add("true");
        static_properties.add("false");

        valid_relations.add(">=");
        valid_relations.add(">");
        valid_relations.add("<=");
        valid_relations.add("<");
        valid_relations.add("==");
        valid_relations.add("!=");

        valid_operators.add("AND");
        valid_operators.add("OR");

        valid_transitions.add("ACTIVATES");
        valid_transitions.add("INHIBITS");

        types.add("STATE");
        types.add("PROPERTY");
        types.add("VALUE");
        types.add("BOOLEAN");

        domain_id_bindings.put("behaviours", "behaviour");
        domain_id_bindings.put("chemicals", "chemical");
        domain_id_bindings.put("links", "link");
        domain_id_bindings.put("states", "state");
        domain_id_bindings.put("morphologies", "morphology");
        domain_id_bindings.put("species", "species");
        domain_id_bindings.put("interactions", "interaction");
        domain_id_bindings.put("interaction_mechanisms", "mechanism");
        domain_id_bindings.put("conditions", "condition");
        domain_id_bindings.put("actions", "action");
        domain_id_bindings.put("initial_conditions", "initial_condition");
        domain_id_bindings.put("behaviours", "behaviour");
        domain_id_bindings.put("exporters", "exporter");
        domain_id_bindings.put("devices", "device");
        domain_id_bindings.put("schedules", "schedule");
        domain_id_bindings.put("surface_properties", "property");
        domain_id_bindings.put("forces", "force");
        domain_id_bindings.put("drawers", "drawer");

        // REMEMBER THIS CONSTANT SECTION IS CURRENTLY UNUSED - using Constants class
        Library.addConstant("DIVISION_OFFSET", 0.1);
        Library.addConstant("PIXELS_PER_MICRON", 5.0);
        Library.addConstant("COLLISION_SPRING_CONSTANT", 10.0);
        Library.addConstant("FLAGELLAR_FORCE_CONSTANT", 10.0);
        Library.addConstant("P_END_RUN", 0.25);
        Library.addConstant("P_END_TUMBLE", 0.35);
        Library.addConstant("P_CONJUGATION", 0.3);
        Library.addConstant("BOND_CELL_SPRING_CONSTANT", 30.0);
        Library.addConstant("BOND_CELL_LENGTH_RESTING", 20.0);
        Library.addConstant("BOND_CELL_LENGTH_BREAKING", 100.0);
        Library.addConstant("BOND_SURFACE_SPRING_CONSTANT", 10.0);
        Library.addConstant("BOND_SURFACE_LENGTH_RESTING", 16.0);
        Library.addConstant("BOND_SURFACE_LENGTH_BREAKING", 100.0);
        Library.addConstant("TIME_STEP", 0.01);
        Library.addConstant("SPHERE_DEFAULT_DIAMETER", 3.0);

        // ---- TYPES ----
        Library.addDomain("behaviours", "behaviour_id", "behaviour_type");
        Library.addDomain("surface_properties", "property_id", "property_type");
        Library.addDomain("exporters", "exporter_id", "exporter_type");
        Library.addDomain("devices", "device_id", "device_type");
        Library.addDomain("interaction_mechanisms", "mechanism_id", "mechanism_type");
        Library.addDomain("interactions", "interaction_id", "interaction_type");
        Library.addDomain("conditions", "condition_id", "condition_type");
        Library.addDomain("actions", "action_id", "action_type");
        Library.addDomain("schedules", "schedule_id", "schedule_type");
        Library.addDomain("states", "state_id", "state_type");
        Library.addDomain("links", "link_id", "link_type");
        Library.addDomain("morphologies", "morphology_id", "morphology_type");
        Library.addDomain("chemicals", "chemical_id", "chemical_type");
        Library.addDomain("species", "species_id", "species_type");
        Library.addDomain("initial_conditions", "initial_condition_id", "initial_condition_key");


        // --- EXAMPLE MODELS ---
        Library.setExamplesDirectory("examples/models/");
        Library.addExampleModel("1_aggregation", new Model1_Aggregation());
        Library.addExampleModel("2_boundaries", new Model2_BoundaryConditions());
        Library.addExampleModel("3_biofilm", new Model3_Biofilm());
        Library.addExampleModel("4_boolean_grn", new Model4_BooleanNetworkGenetics());
        Library.addExampleModel("5_nutrients", new Model5_NutrientDependence());
        Library.addExampleModel("6_morphogenesis_toy", new Model6_MorphogenesisToy());
        Library.addExampleModel("7_membrane_transport", new Model7_MembraneTransport());
        Library.addExampleModel("8_colony", new Model8_Colony());
        Library.addExampleModel("9_sbml", new Model9_SBMLIntegration());
        Library.addExampleModel("10_microscopy_loading", new Model10_MicroscopyLoading());
        Library.addExampleModel("11_boundary_interfaces", new Model11_BoundaryInterfaces());
        Library.addExampleModel("12_triggers", new Model12_Triggers());
        Library.addExampleModel("13_differential_equations", new Model13_DifferentialEquations());
        Library.addExampleModel("14_hertzian_contact", new Model14_HertzianContact());
        Library.addExampleModel("16_gillespie", new Model16_Gillespie());
        Library.addExampleModel("17_biofilm_2D", new Model17_2DVerticalBiofilm());
        Library.addExampleModel("18_chemotaxis", new Model18_Chemotaxis());
        //Library.addExampleModel("21_sbml_and_microscopyimage", new Model21_SBMLMicroscopyLoading());
        Library.addExampleModel("22_conjugation", new Model22_Conjugation());

        // --- EXAMPLE BENCHES ---
        Library.addExampleBench("coaggregation", "Coaggregation model (small)");
        Library.addExampleBench("biofilm_colonisation", "Simple model of bacteria colonisation a surface");
        Library.addExampleBench("colony_growth", "Colony of bacillus cells growing from a single cell");
        Library.addExampleBench("sbml_example", "Example of integrating SBML models to describe reactions inside cells");
        Library.addExampleBench("load_colony", "Example of loading an initial condition from a previous geometry snapshot");
        Library.addExampleBench("chemotaxis", "Example of chemotaxis");
        Library.addExampleBench("tut4_bench", "Tutorial 4 workbench");
        Library.addExampleBench("gillespie", "Example of gillespie reactions compartmentalised in a population model");
        Library.addExampleBench("parameter_sensitivity_analysis_example", "Example of parameter sensitivity analysis - characterising the population of infected cells for different conjugation rates");
        //Library.addExampleBench("tut9_bench", "Tutorial 9 workbench");

        // --- WALKTHROUGHS ----
        Library.addWalkthrough("1_ What it all is", "");
        Library.addWalkthrough("2_ How to create a model", "");

        // --- CONDITION FUNCTIONS ---
        Library.addCondition("touched_surface_with", new cTouchedSurface());
        Library.addCondition("touched_cell", new cTouchedCell());
        Library.addCondition("concentration_threshold", new cConcentrationThreshold());
        Library.addCondition("concentration_vs_concentration", new cConcentrationCompare());
        Library.addCondition("has_interactions", new cHasInteraction());
        Library.addCondition("world_time", new cWorldTime());
        Library.addCondition("general_condition", new cCondition());

        // --- ACTION FUNCTIONS ---
        Library.addAction("general_action", new aAction());
        Library.addAction("divide", new aDivide());
        Library.addAction("change_colour", new aChangeColour());
        Library.addAction("change_state", new aChangeStateValue());
        Library.addAction("new_behaviour", new aNewBehaviour());
        Library.addAction("remove_behaviour", new aRemoveBehaviour());
        Library.addAction("produce_child", new aProduceChild());
        Library.addAction("kill_cell", new aKillCell());
        Library.addAction("behaviour_activity", new aBehaviourActivity());
        Library.addAction("probabilistic_action", new aProbabilisticAction());
        Library.addAction("break_interactions", new aBreakInteractions());
        Library.addAction("delayed_action", new aDelayedAction());

        // --- INITIAL CONDITIONS ---
        Library.addInitialCondition("initial_population", new InitialPopulation());
        Library.addInitialCondition("initial_population_in_area", new InitialPopulationInArea());
        Library.addInitialCondition("initial_population_image", new InitialPopulationFromImage());
        Library.addInitialCondition("initial_population_microscopy_image", new InitialPopulationFromMicroscopyImage());
        Library.addInitialCondition("initial_cell_position", new InitialCellPosition());
        Library.addInitialCondition("initial_chemical_concentration", new InitialChemicalConcentration());
        Library.addInitialCondition("initial_chemical_concentration_everywhere", new InitialChemicalConcentrationEverywhere());
        Library.addInitialCondition("initial_chemical_quantity", new InitialChemicalQuantity());
        Library.addInitialCondition("initial_chemical_quantity_everywhere", new InitialChemicalQuantityEverywhere());
        Library.addInitialCondition("initial_grid_of_cells", new InitialGridOfCells());
        Library.addInitialCondition("initial_intracellular_chemical_quantity", new InitialIntracellularChemicalQuantity());
        Library.addInitialCondition("initial_cell_state_activity", new InitialCellStateActivity());

        // --- INTERACTIONS ---
        Library.addInteraction("specific_interaction", new SpecificInteraction());

        // --- SURFACE PROPERTIES ---
        Library.addSurfaceProperty("adhesive", new AdhesiveProperty());

        // --- INTERACTION MECHANISMS ---
        Library.addInteractionMechanism("spring_mechanism", new SpringMechanism());


        // --- STRUCTURES ---
        Library.addStructure("flux", new ChemicalFlux());
        Library.addStructure("fluxes", new ChemicalFlux(), true);
        Library.addStructure("chemical_fluxes", new ChemicalFlux(), true);
        Library.addStructure("bacterial_fluxes", new BacterialFlux(), true);
        Library.addStructure("membrane_flux", new MembraneFlux());
        Library.addStructure("membrane_fluxes", new MembraneFlux(), true);
        Library.addStructure("environment_interface", new EnvironmentInterface());
        Library.addStructure("environment_interfaces", new EnvironmentInterface(), true);
        Library.addStructure("boundary_data", new BoundaryData());
        Library.addStructure("properties", new BoundaryData());
        Library.addStructure("sites", new BindingSite(), true);
        Library.addStructure("nodes", new BooleanNetworkNode(), true);
        Library.addStructure("edges", new BooleanRule(), true);
        Library.addStructure("reactions", new ComplexReaction(), true);
        Library.addStructure("equations", new DifferentialEquation(), true);
        Library.addStructure("species", new Species());
        Library.addStructure("kinetic_reactions", new KineticReaction(), true);
        Library.addStructure("colour", new Colour());

        // --- LINKS ---
        Library.addLink("state_to_behaviour", new BindStateToBehaviourActivity());
        Library.addLink("behaviour_to_state", new BindBehaviourActivityToState());
        //Library.addLink("sensor_activation", new SensorActivation());
        //Library.addLink("reaction_link", new ReactionLink());
        Library.addLink("surface_sensor", new SurfaceSensor());
        //Library.addLink("biofilm_sensor", new BiofilmSensor());
        Library.addLink("state_to_state", new StateStateLink());
        Library.addLink("state_is_external_concentration", new StateIsExternalConcentration());

        // --- STATES ---
        Library.addState("state", new State());
        Library.addState("quantitative_species", new Species());
        //Library.addState("chemical_species", new Species("", "chemical"));
        //Library.addState("chemical_species", new Species());


        // --- NETWORKS ---
        Library.addNetwork("boolean_network", new BooleanNetwork());

        // --- MODULES ---
        Library.addModule("mitosis", new Mitosis());
        Library.addModule("constant_growth", new ConstantGrowth());
        //Library.addModule("reaction_kinetic_growth", new ReactionKineticGrowth());

        Library.addModule("random_walk", new RandomWalk());
        Library.addModule("eps_secretion", new EPSProduction());
        Library.addModule("pressure_death", new PressureDeath());
        Library.addModule("toxicity", new Toxicity());
        Library.addModule("chemotaxis", new Chemotaxis());
        Library.addModule("run_tumble", new RunTumble());
        Library.addModule("membrane", new Membrane());
        //Library.addModule("hertzian", new HertzianTheory());
        Library.addModule("cell_adhesion", new CellAdhesion());
        //Library.addModule("non_specific", new NonSpecific());
        Library.addModule("conjugation", new Conjugation());

        Library.addModule("sbml", new SBMLModule());
        Library.addModule("gillespie", new GillespieReactions());
        //Library.addModule("logic", new CellNetwork<BooleanNetworkNode>());
        //Library.addModule("boolean_network", new BooleanGRN());
        Library.addModule("boolean_grn", new BooleanGRN());
        //Library.addModule("synthesizing_grn", new SynthesizingGRN());
        Library.addModule("differential_equations", new DifferentialGRNexp4j());
        //Library.addModule("reaction_grn", new ReactionGRN());
        //Library.addModule("ode_grn", new DifferentialGRNSimple());
        //Library.addModule("promotor_synth_grn", new PromotorSynthesizingGRN());
        Library.addModule("reporter", new Reporter());
        Library.addModule("trigger", new CellularTrigger());
        Library.addModule("periodic_action", new PeriodicAction());
        //Library.addModule("raf_reporter", new RAFReporter());
        Library.addModule("boolean_reporter", new BooleanReporter());
        //Library.addModule("repressilator", new QuorumRepressilator());


        // --- TRANSPORT MECHANISM ---
        Library.addTransportMechanism("active", new ActiveTransport());
        Library.addTransportMechanism("passive", new PassiveTransport());

        // --- AGENTS ---
        Library.addAgent("cell", new Cell());
        Library.addAgent("eps", new EPSParticle());

        // --- WORLD ---
        Library.addWorld("3D_world", new World3D());
        Library.addWorld("2D_world", new World2D());

        // --- SPECIES ---
        Library.addSpecies("cell", new SpeciesTemplate());
        Library.addSpecies("eps", new EPSTemplate());

        // --- GEOMETRY ---
        Library.addGeometry("sphere", new Sphere());

        // --- CHEMICALS ---
        Library.addChemical("chemical", new Chemical(true));
        Library.addChemical("intracellular_only_chemical", new Chemical(false));

        // --- FORCES ---
        Library.addForce("gravity", new Gravity());
        Library.addForce("brownian", new Brownian());
        Library.addForce("friction", new Friction());
        Library.addForce("interactions_force", new Interactions());
        Library.addForce("collisions", new Collisions());
        Library.addForce("collisions_extended", new CollisionsCapsular());
        Library.addForce("collisions_complete", new CollisionsCompleteFixed());
        Library.addForce("collisions_hertzian", new CollisionsHertzian());
        Library.addForce("collisions_nonspecific", new CollisionsNonSpecific());
        Library.addForce("dlvo", new DLVO());

        // --- BOUNDARIES ---
        Library.addBoundary("solid", new SolidBoundary());
        Library.addBoundary("cyclical", new CyclicalBoundary());
        Library.addBoundary("no_return", new NoReturnBoundary());

        // ---- DEVICE ----
        //Library.addDevice("fluid_shearing", new FluidShearing());
        Library.addDevice("chemostat", new Chemostat());
        Library.addDevice("bactostat", new Bactostat());
        Library.addDevice("chemical_source", new ChemicalSource());
        Library.addDevice("chemical_sink", new ChemicalSink());
        Library.addDevice("chemical_pool", new ChemicalPool());
        Library.addDevice("camera", new Camera());

        // ---- EXPORTER ----
        Library.addExporter("timers", new TimersExporter());
        //Library.addExporter("bonds", new InteractionExporter());
        //Library.addExporter("aggregate", new AggregateExporter());
        //Library.addExporter("aggregate_size", new AggregateSizeExporter());
        //Library.addExporter("non_specific_aggregate_size", new NonSpecificAggregateSizeExporter());
        //Library.addExporter("biofilm_height", new BiofilmHeightExporter());
        //Library.addExporter("biofilm_map", new BiofilmHeightMapExporter());
        //Library.addExporter("biofilm_profiler", new BiofilmProfileExporter());
        Library.addExporter("sampler", new Sampler());
        //Library.addExporter("grid_sampler", new GridSampler());
        Library.addExporter("geometry_image", new GeometryImageExporter());
        //Library.addExporter("radial_concentration", new MicrosensorRadialExporter());
        Library.addExporter("microsensor", new MicrosensorExporter());
        //Library.addExporter("compartment_counter", new CompartmentCounterExporter());
        Library.addExporter("orientation", new CellOrientationExporter());
        Library.addExporter("positional_cell_chemical", new CellChemicalExporter());

        // ---- SAMPLES -----
        Library.addSample("WorldTime", new WorldTime());
        Library.addSample("ExecutionTime", new ExecutionTime());
        Library.addSample("CellNumber", new CellNumber());
        Library.addSample("CellCondition", new CellCondition());
        Library.addSample("CellChemicalQuantity", new CellChemicalQuantity());
        Library.addSample("CellChemicalConcentration", new CellChemicalConcentration());
        Library.addSample("CellularState", new CellularState());
        Library.addSample("AverageCellularState", new AverageCellularState());
        Library.addSample("AverageIntracellularQuantity", new AverageIntracellularQuantity());
        Library.addSample("TotalChemicalQuantity", new TotalChemicalQuantity());
        Library.addSample("TotalIntracellularChemicalQuantity", new TotalIntracellularChemicalQuantity());
        Library.addSample("TotalExtracellularChemicalQuantity", new TotalExtracellularChemicalQuantity());
        Library.addSample("TotalCellularState", new TotalCellularState());
        Library.addSample("TotalBiomass", new TotalBiomass());
        Library.addSample("ChemicalConcentrationAtPosition", new ChemicalConcentrationAtPosition());
        Library.addSample("ExtracellularChemicalConcentration", new ExtracellularChemicalConcentration());
        Library.addSample("AverageIntracellularConcentration", new AverageIntracellularConcentration());
        Library.addSample("MSD", new MSD());
        Library.addSample("VAC", new VAC());

        // ---- GRID SAMPLES ----
        Library.addGridSample("extracellular_concentration", new GridExtracellularConc());
        Library.addGridSample("intracellular_concentration", new GridIntracellularConc());
        Library.addGridSample("cell_state", new GridCellState());
        Library.addGridSample("state_at_position", new GridPositionalSample());

        // ---- KINETIC FACTORS ----
        Library.addKineticFactor("monod", new MonodKinetic());
        Library.addKineticFactor("basic", new Kinetic());
        Library.addKineticFactor("inhibition", new InhibitingKinetic());

        // ---- MORPHOLOGIES ----
        Library.addMorphology("bacillus", new BacillusMorphology());
        Library.addMorphology("coccus", new CoccusMorphology());

        // ---- SCHEDULES ----
        Library.addSchedule("export_periodically", new ExportPeriodically());
        Library.addSchedule("camera_pan", new CameraPan());
        Library.addSchedule("camera_rotate", new CameraRotate());
        Library.addSchedule("pipette_event", new PipetteEvent());
        Library.addSchedule("save_and_exit", new SaveAndExit());

        // ---- SCHEDULER ----
        Library.addScheduler("multi_thread", new MultiThreadScheduler());

        // ---- DRAWER ----
        Library.addDrawer("pressure", new BacteriaPressureDrawer());
        Library.addDrawer("neighbours", new NeighbourLineDrawer());
        Library.addDrawer("geometry_ids", new GeometryIdDrawer());
        Library.addDrawer("state_drawer", new StateDrawer());
        Library.addDrawer("species_type", new SpeciesTypeDrawer());
        Library.addDrawer("mass_value", new MassValueDrawer());
        Library.addDrawer("volume_value", new VolumeValueDrawer());
        Library.addDrawer("velocity_value", new VelocityValueDrawer());
        Library.addDrawer("velocity_colour", new VelocityColouredDrawer());
        Library.addDrawer("intracellular_chemical_drawer", new IntracellularChemicalDrawer());
        Library.addDrawer("chemical_colour_voxel2D", new Chemical2DVoxelDrawer());
    }


    /** Model Domains **/
    public static void addDomain(String domain, String domain_id, String domain_type){
        addID(domain, domain_id);
        addType(domain, domain_type);
    }

    /** Type Library **/
    public static String getType(String type_id){
        return type_map.get(type_id);
    }
    public static void addType(String type_id, String type){
        type_map.put(type_id, type);
    }
    public static HashMap<String, String> getTypeMap() {
        return type_map;
    }

    /** ID Library **/
    public static String getID(String the_id){
        return id_map.get(the_id);
    }
    public static void addID(String key, String the_id){
        id_map.put(key, the_id);
    }
    public static HashMap<String, String> getIDMap() {
        return id_map;
    }

    /** Constants Library **/
    public static void addConstant(String constant_id, Double value){
        constants.put(constant_id.intern(), value);
    }
    public static Double getConstant(String constant_id){
        return constants.get(constant_id);
    }
    public static HashT<String, Double> getConstantsMap(){
        return constants;
    }

    /** iBehaviour Library **/
    public static void addModule(String module_id, iBehaviour module){
        behaviours.put(module_id.intern(), module);
        module.setBehaviourType(module_id.intern());
    }
    public static iBehaviour getModule(String module_id){
        return behaviours.get(module_id);
    }
    public static HashMap<String, iBehaviour> getModulesMap() {
        return behaviours;
    }

    /** Force Library **/
    public static PhysicalForce getForce(String force_id){
        return forces.get(force_id);
    }
    public static void addForce(String force_id, PhysicalForce force){
        forces.put(force_id, force);
    }
    public static HashMap<String, PhysicalForce> getForcesMap() {
        return forces;
    }

    /** Agent Library **/
    public static void addAgent(String type, Agent agent){
        agents.put(type.intern(), agent);
    }
    public static Agent getAgent(String type){
        return agents.get(type);
    }
    public static HashMap<String, Agent> getAgentMap() {
        return agents;
    }

    /** PhysicalNode Library **/
    public static void addNode(String type, PhysicalNode node){
        node_map.put(type.intern(), node);
    }
    public static PhysicalNode getNode(String type){
        return node_map.get(type);
    }
    public static HashMap<String, Geometry> getNodeMap() {
        return geometries;
    }

    /** Geometry Library **/
    public static void addGeometry(String geometry_id, Geometry geometry){
        geometries.put(geometry_id.intern(), geometry);
    }
    public static Geometry getGeometry(String geometry_id){
        return geometries.get(geometry_id);
    }
    public static HashMap<String, Geometry> getGeometryMap() {
        return geometries;
    }

    /** Physical systems Library **/
    public static void addPhysicalSystem(String system_id, PhysicsSolver system){
        physical_systems_map.put(system_id.intern(), system);
    }
    public static PhysicsSolver getPhysicalSystem(String system_id){
        return physical_systems_map.get(system_id);
    }
    public static HashMap<String, PhysicsSolver> getPhysicalSystemsMap() {
        return physical_systems_map;
    }

    /** Collision systems Library **/
    public static void addCollisionSystem(String system_id, CollisionSolver system){
        collision_systems_map.put(system_id.intern(), system);
    }
    public static CollisionSolver getCollisionSystem(String system_id){
       return collision_systems_map.get(system_id);
    }
    public static HashMap<String, CollisionSolver> getCollisionSystemsMap() {
        return collision_systems_map;
    }

    /** Diffusion systems Library **/
    public static void addDiffusionSystem(String system_id, DiffusionSolver system){
        diffusion_systems_map.put(system_id.intern(), system);
    }
    public static DiffusionSolver getDiffusionSystem(String system_id){
        return diffusion_systems_map.get(system_id);
    }
    public static HashMap<String, DiffusionSolver> getDiffusionSystemsMap() {
        return diffusion_systems_map;
    }

    /** Trigger Library **/
    public static iTrigger getTrigger(String trigger_id){
        return trigger_map.get(trigger_id);
    }
    public static void addTrigger(String trigger_id, iTrigger trigger){
        trigger_map.put(trigger_id, trigger);
    }
    public static HashMap<String, iTrigger> getTriggerMap() {
        return trigger_map;
    }

    /** Device Library **/
    public static void addDevice(String device_id, Device device){
        devices.put(device_id.intern(), device);
        device.setDeviceId(device_id.intern());
    }
    public static Device getDevice(String device_id){
        return devices.get(device_id);
    }
    public static HashMap<String, Device> getDevicesMap() {
        return devices;
    }

    /** Exporter Library **/
    public static void addExporter(String exporter_id, Exporter exporter){
        exporters.put(exporter_id.intern(), exporter);
        exporter.setExporterType(exporter_id.intern());
    }
    public static Exporter getExporter(String exporter_id){
        return exporters.get(exporter_id);
    }
    public static HashMap<String, Exporter> getExportersMap() {
        return exporters;
    }

    /** Links Library **/
    public static void addLink(String link_id, iLink link){
        links.put(link_id.intern(), link);
    }
    public static iLink getLink(String link_id){
        return links.get(link_id);
    }
    public static HashMap<String, iLink> getLinkMap() {
        return links;
    }

    /** States Library **/
    public static void addState(String state_id, iState state){
        states.put(state_id.intern(), state);
    }
    public static iState getState(String state_id){
        return states.get(state_id);
    }
    public static HashMap<String, iState> getState() {
        return states;
    }

    /** Networks Library **/
    public static void addNetwork(String network_id, iNetwork network){
        network_map.put(network_id.intern(), network);
    }
    public static iNetwork getNetwork(String network_id){
        return network_map.get(network_id);
    }
    public static HashMap<String, iNetwork> getNetworkMap() {
        return network_map;
    }

    /** Boundaries library **/
    public static void addBoundary(String boundary_id, BoundaryCondition boundary){
        boundaries.put(boundary_id.intern(), boundary);
    }
    public static BoundaryCondition getBoundary(String boundary_id){
        return boundaries.get(boundary_id);
    }
    public static HashMap<String, BoundaryCondition> getBoundaryMAp() {
        return boundaries;
    }

    /** Boundaries library **/
    public static void addScheduler(String scheduler_id, iScheduler scheduler){
        scheduler_map.put(scheduler_id.intern(), scheduler);
    }
    public static iScheduler getScheduler(String scheduler_id){
        return scheduler_map.get(scheduler_id);
    }
    public static HashMap<String, iScheduler> getScheulderMap() {
        return scheduler_map;
    }

    /** Auxillary library **/
    public static void addSchedule(String auxiliary_id, iSchedule auxiliary){
        schedules.put(auxiliary_id.intern(), auxiliary);
    }
    public static iSchedule getSchedule(String auxiliary_id){
        return schedules.get(auxiliary_id);
    }
    public static HashMap<String, iSchedule> getScheduleMap() {
        return schedules;
    }

    /** Transport library **/
    public static void addTransportMechanism(String transport_id, iTransportMechanism transport_mechanism){
        membrane_transport.put(transport_id.intern(), transport_mechanism);
    }
    public static iTransportMechanism getTransportMechanism(String transport_id){
        return membrane_transport.get(transport_id);
    }
    public static HashMap<String, iTransportMechanism> getTransportMechanismMap() {
        return membrane_transport;
    }

    /** Morphology library **/
    public static void addMorphology(String moprhology_id, iMorphology morphology){
        morphologies.put(moprhology_id.intern(), morphology);
    }
    public static iMorphology getMorphology(String morphology_d){
        return morphologies.get(morphology_d);
    }
    public static HashMap<String, iMorphology> getMorphologyMap() {
        return morphologies;
    }

    /** Initial condition library **/
    public static void addInitialCondition(String initial_id, iInitialCondition initial){
        initial_conditions.put(initial_id.intern(), initial);
    }
    public static iInitialCondition getInitialCondition(String initial_id){
        return initial_conditions.get(initial_id);
    }
    public static HashMap<String, iInitialCondition> getInitialConditionsMap() {
        return initial_conditions;
    }

    /** Species library **/
    public static void addSpecies(String species_id, iSpeciesTemplate species_template){
        species.put(species_id.intern(), species_template);
    }
    public static iSpeciesTemplate getSpecies(String species_id){
        return species.get(species_id);
    }
    public static HashMap<String, iSpeciesTemplate> getSpeciesMap() {
        return species;
    }

    /** World library **/
    public static void addWorld(String world_id, iWorldTemplate world_template){
        world.put(world_id.intern(), world_template);
    }
    public static iWorldTemplate getWorld(String world_id){
        return world.get(world_id);
    }
    public static HashMap<String, iWorldTemplate> getWorldMap() {
        return world;
    }

    /** Chemical library **/
    public static void addChemical(String chemical_id, Chemical chemical){
        chemicals.put(chemical_id.intern(), chemical);
    }
    public static Chemical getChemical(String chemical_id){
        return chemicals.get(chemical_id);
    }
    public static HashMap<String, Chemical> getChemicalMap() {
        return chemicals;
    }

    /** Sample library **/
    public static void addSample(String sample_id, iSample sample){
        samples.put(sample_id.intern(), sample);
    }
    public static iSample getSample(String sample_id){
        return samples.get(sample_id);
    }
    public static HashMap<String, iSample> getSampleMap() {
        return samples;
    }

    /** Grid sample library **/
    public static void addGridSample(String sample_id, iGridSample sample){
        grid_samples.put(sample_id.intern(), sample);
    }
    public static iGridSample getGridSample(String sample_id){
        return grid_samples.get(sample_id);
    }
    public static HashMap<String, iGridSample> getGridSampleMap() {
        return grid_samples;
    }

    /** Chemical interface library **/
    public static void addChemicalInterface(String chemical_interface_id, iChemicalInterface chemical_interface){
        chemical_interfaces.put(chemical_interface_id.intern(), chemical_interface);
    }
    public static iChemicalInterface getChemicalInterface(String chemical_interface_id){
        return chemical_interfaces.get(chemical_interface_id);
    }
    public static HashMap<String, iChemicalInterface> getChemicalInterfaceMap() {
        return chemical_interfaces;
    }

    /** Interactions library **/
    public static void addInteraction(String interaction_id, iInteraction interaction){
        interactions.put(interaction_id.intern(), interaction);
    }
    public static iInteraction getInteraction(String interaction_id){
        return interactions.get(interaction_id);
    }
    public static HashMap<String, iInteraction> getInteractionsMap() {
        return interactions;
    }

    /** Interaction mechanism ibrary **/
    public static void addInteractionMechanism(String mechanism_id, iInteractionMechanism mechanism){
        interaction_mechanisms.put(mechanism_id.intern(), mechanism);
    }
    public static iInteractionMechanism getInteractionMechanism(String mechanism_id){
        return interaction_mechanisms.get(mechanism_id);
    }
    public static HashMap<String, iInteractionMechanism> getInteractionMechanismsMap() {
        return interaction_mechanisms;
    }

    /** Structures library **/
    public static void addStructure(String mechanism_id, Object mechanism){
        addStructure(mechanism_id, mechanism, false);
    }
    public static void addStructure(String mechanism_id, Object mechanism, boolean is_model_domain){
        if(is_model_domain)
            sub_model_domains.add(mechanism_id);

        structure_bindings.put(mechanism_id, mechanism.getClass().getSimpleName());
        structures.put(mechanism_id.intern(), mechanism);
    }
    public static Object getStructure(String mechanism_id){
        return structures.get(mechanism_id);
    }
    public static HashMap<String, Object> getStructuresMap() {
        return structures;
    }

    /** Structures library **/
    public static void addSurfaceProperty(String property_id, iSurfaceProperty property){
        surface_properties.put(property_id.intern(), property);
    }
    public static iSurfaceProperty getSurfaceProperty(String property_id){
        return surface_properties.get(property_id);
    }
    public static HashMap<String, iSurfaceProperty> getSurfacePropertyMap() {
        return surface_properties;
    }

    /** Kinetic factors library **/
    public static void addKineticFactor(String property_id, iKineticFactor property){
        kinetic_factors.put(property_id.intern(), property);
    }
    public static iKineticFactor getKineticFactor(String property_id){
        return kinetic_factors.get(property_id);
    }
    public static HashMap<String, iKineticFactor> getKineticFactorMap() {
        return kinetic_factors;
    }

    /** Action functions library **/
    public static void addAction(String action_id, Action action){
        actions.put(action_id.intern(), action);
    }
    public static Action getAction(String action_id){
        return actions.get(action_id);
    }
    public static HashMap<String, Action> getActionMap() {
        return actions;
    }

    /** Condition functions library **/
    public static void addCondition(String condition_id, Condition condition){
        conditions.put(condition_id.intern(), condition);
    }
    public static Condition getCondition(String condition_id){
        return conditions.get(condition_id);
    }
    public static HashMap<String, Condition> getConditionMap() {
        return conditions;
    }

    /** Drawers library **/
    public static void addDrawer(String drawer_id, Drawer drawer){
        drawers.put(drawer_id.intern(), drawer);
    }
    public static Drawer getDrawer(String drawer_id){
        return drawers.get(drawer_id);
    }
    public static HashMap<String, Drawer> getDrawerMap() {
        return drawers;
    }

    /** Example model library **/
    public static String getExamplesFileName(Class aClass){
        for(Map.Entry<String, Model> example_model_entry : getExampleModelsMap().entrySet())
            if(example_model_entry.getValue().getClass().getSimpleName().equals(aClass.getSimpleName()))
                return examples_directory + example_model_entry.getKey() + ".json";
        return examples_directory + "unnamed_model.json";
    }
    public static void setExamplesDirectory(String directory){
        examples_directory = directory;
    }
    public static String getExamplesDirectory(){
        return examples_directory;
    }
    public static void addExampleModel(String model_id, Model model){
        example_models.put(model_id.intern(), model);
        model.model_name = model_id;
    }
    public static Model getExampleModel(String model_id){
        return example_models.get(model_id);
    }
    public static HashMap<String, Model> getExampleModelsMap() {
        return example_models;
    }

    /** Example workbenches library **/
    public static void addExampleBench(String bench_id, String description){
        example_benches.put(bench_id.intern(), description);
    }
    public static String getExampleBench(String bench_id){
        return example_benches.get(bench_id);
    }
    public static HashMap<String, String> getExampleBenchesMap() {
        return example_benches;
    }

    /** Example workbenches library **/
    public static void addWalkthrough(String walkthrough_id, String walkthrough_file){
        walkthroughs.put(walkthrough_id.intern(), walkthrough_file);
    }
    public static String getWalkthrough(String walkthrough_id){
        return walkthroughs.get(walkthrough_id);
    }
    public static HashMap<String, String> getWalkthroughsMap() {
        return walkthroughs;
    }
}
