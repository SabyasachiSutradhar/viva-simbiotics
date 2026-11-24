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

package simbiotics.core.model;

import cx3dp.utilities.Matrix;
import simbiotics.utils.orientation.Axis;
import simbiotics.utils.orientation.AxisFace;
import simbiotics.core.objects.BindingSite;
import simbiotics.library.chemistry.Chemical;
import simbiotics.utils.json.JSONBuilder;
import simbiotics.core.engine.Simbiotics;
import simbiotics.core.engine.SimbioticsConfig;
import simbiotics.visualisation.ui.GUIManager;
import simbiotics.core.engine.Simulator;
import simbiotics.core.boundaries.BoundaryCondition;
import simbiotics.plugs.interfaces.iSurfaceProperty;
import simbiotics.core.solvers.CollisionSolver;
import simbiotics.core.solvers.DiffusionSolver;
import simbiotics.core.solvers.PhysicsSolver;
import simbiotics.plugs.base.Exporter;
import simbiotics.plugs.interfaces.*;
import simbiotics.visualisation.graphics.drawers.Drawer;
import simbiotics.visualisation.graphics.render.GUIFrame;
import simbiotics.library.links.triggers.base.Action;
import simbiotics.library.links.triggers.base.Condition;
import simbiotics.library.loader.parsers.ParameterParser;
import simbiotics.loader.Loader;
import simbiotics.utils.files.FileManager;
import simbiotics.core.engine.Constants;
import simbiotics.utils.maths.Maths;
import simbiotics.library.structures.Pair;
import simbiotics.utils.tools.model_encoding.CellEncoding;
import simbiotics.utils.tools.model_encoding.PopulationEncoding;
import simbiotics.plugs.interfaces.iEncoding;

import java.io.*;
import java.lang.reflect.Field;
import java.lang.reflect.Type;
import java.util.ArrayList;
import java.util.Map;

/**
 * Created by jonny on 14/07/15.
 */
public class Model implements Serializable {

    /* Model name and simulator relating to this model */
    public String model_name;
    protected Simulator simulator;

    /** Model constructor(s) **/
    public Model(){
        this("default_model");
    }
    public Model(String model_name){
        this.model_name = model_name;
    }

    /** Build the model **/
    public void build(){}
    public void initialiseState(){}

    /** Called at each iteration of the simulation **/
    public void prestep(){}
    public void poststep(){}

    /** Instantiate and initialise an instance of a given model **/
    public static Model initialise(Class model_class){
        return initialise(model_class, true);
    }
    public static Model initialise(Class model_class, boolean load_library){
        Model model = null;
        try{
            model = (Model)model_class.newInstance();
        }catch(InstantiationException e){
            e.printStackTrace();
        }catch(IllegalAccessException e){
            e.printStackTrace();
        }

        if(load_library){
            Loader.initialise();
            Loader.loadLibraries();
        }
        Simbiotics.initialise();
        Simbiotics.generateSimulatorAndParseParameters(model);
        System.out.println("-----------------------------------------");
        System.out.println(Loader.configuration == null ? SimbioticsConfig.print() : Loader.configuration);
        Simbiotics.buildAndRun(model);
        return model;
    }

    public void defineInitialCondition(iInitialCondition initial_condition){
        defineInitialCondition(initial_condition, initial_condition.getID());
    }
    public void defineInitialCondition(iInitialCondition initial_condition, String initial_id){
        simulator.getWorld().installInitialCondition(initial_id, initial_condition);
    }
    public void defineInitialChemicalConcentration(double[] position, Pair concentration_data){
        simulator.getWorld().installInitialChemicalConcentration(position, concentration_data);
    }
    public void defineInitialChemicalConcentration(Pair concentration_data){
        simulator.getWorld().installInitialChemicalConcentration(new double[]{Double.MIN_EXPONENT, Double.MAX_EXPONENT, Double.MIN_EXPONENT}, concentration_data);
    }
    public void defineInitialChemicalQuantity(double[] position, Pair quantity_data){
        simulator.getWorld().installInitialChemicalQuantity(position, quantity_data);
    }

    public void defineGUIFrameBuilder(String frame_id, iGUIBuilder gui_builder){
        GUIManager.getInstance().installFrameBuilder(frame_id, gui_builder);
    }

    public void defineInitialVelocity(double velocity, double standard_deviation){
        simulator.getWorld().setInitialVelocity(velocity, standard_deviation);
    }

    /** Install a boundary condition **/
    public void defineBoundary(Axis axis, BoundaryCondition boundary_condition){
        simulator.getWorld().installBoundary(axis, boundary_condition);
    }

    /** Install a boundary condition **/
    public void defineBoundary(Axis axis, AxisFace axis_face, BoundaryCondition boundary_condition){
        simulator.getWorld().installBoundary(axis, axis_face, boundary_condition);
    }

    /** Install a condition **/
    public void defineCondition(Condition condition, String condition_id){
        simulator.getWorld().installCondition(condition, condition_id);
    }

    /** Install an action **/
    public void defineAction(Action action, String action_id){
        simulator.getWorld().installAction(action, action_id);
    }

    /** Install a device **/
    public void defineDevice(iDevice device, String device_key){
        simulator.getWorld().installDevice(device, device_key);
    }

    /** Install a new cell template **/
    public void defineCellSpecies(iCellSpecies cell_template){
        simulator.getWorld().defineCellSpecies(cell_template);
    }

    /** Install a cell module **/
    public void defineCellBehaviour(iBehaviour module, String module_id){
        simulator.getWorld().installCellBehaviour(module, module_id);
    }

    public void defineCellBehaviour(iBehaviour module, String module_type, String module_id){
        simulator.getWorld().installCellBehaviour(module, module_type, module_id);
    }

    /** Install a chemical **/
    public void defineChemicalSpecies(Chemical chemical){
        simulator.getWorld().installChemicalSpecies(chemical);
    }

    /** Install an interaction **/
    public void defineInteraction(iInteraction interaction){
        simulator.getWorld().installInteraction(interaction);
    }

    /** Install an interaction mechanism **/
    public void defineInteractionMechanism(iInteractionMechanism mechanism){
        simulator.getWorld().installInteractionMechanism(mechanism);
    }

    /** Install an interaction mechanism **/
    public void defineInteractionMechanism(iInteractionMechanism mechanism, String mechanism_id){
        simulator.getWorld().installInteractionMechanism(mechanism, mechanism_id);
    }

    /** Install an transport mechanism **/
    public void defineTransportMechanism(iTransportMechanism mechanism){
        simulator.getWorld().installTransportMechanism(mechanism);
    }

    /** Install a surface property **/
    public void defineSurfaceProperty(iSurfaceProperty mechanism){
        simulator.getWorld().installSurfaceProperty(mechanism);
    }

    /** Install a surface property **/
    public void defineSurfaceProperty(iSurfaceProperty mechanism, String property_id){
        simulator.getWorld().installSurfaceProperty(mechanism, property_id);
    }

    /** Install a interaction **/
    public void defineMorphology(iMorphology morphology, String morhology_id){
        simulator.getWorld().installMorphology(morphology, morhology_id);
    }

    /** Install a interaction **/
    public void defineState(iState state){
        simulator.getWorld().installState(state, state.getStateId());
    }
    public void defineState(iState state, String state_id){
        simulator.getWorld().installState(state, state_id);
    }

    /** Install a interaction **/
    public void defineLink(iLink link, String link_id){
        simulator.getWorld().installLink(link, link_id);
    }

    /** Install a binding site **/
    public void defineBindingSite(BindingSite binding_site){
        simulator.getWorld().installBindingSite(binding_site);
    }

    /** Define the physical system **/
    public void definePhysics(PhysicsSolver physical_system){
        simulator.getWorld().installPhysicsSolver(physical_system);
    }

    /** Define the diffusion system **/
    public void defineDiffusion(DiffusionSolver diffusion_system){
        simulator.getWorld().installDiffusionSolver(diffusion_system);
    }

    /** Define the diffusion system **/
    public void defineCollisions(CollisionSolver collision_system){
        simulator.getWorld().installCollisionSolver(collision_system);
    }

    /** Define the world **/
    public void defineWorldSize(double simulation_width){
        simulation_width /= 2;
        simulator.getWorld().installWorldSize(-simulation_width, simulation_width, -simulation_width, simulation_width, -simulation_width, simulation_width);
    }

    /** Define the world **/
    public void defineWorldSize(double world_x, double world_y, double world_z){
        world_x /= 2;
        world_y /= 2;
        world_z /= 2;
        simulator.getWorld().installWorldSize(-world_x, world_x, -world_y, world_y, -world_z, world_z);
    }

    public void defineTemperature(double temperature){
        simulator.getWorld().setTemperature(temperature);
    }
    public void defineConstant(String constant_id, double constant_value){
        Constants.defineConstant(constant_id, constant_value);
    }

    public void defineChemicalInterface(iDevice chemical_interface, String chemical_source_id){
        System.out.println("Model.defineChemicalInterface () Not implemented");
        //simulator.getWorld().installChemicalInterface(chemical_interface, chemical_source_id);
    }

    public void defineSchedule(iSchedule schedule){
        simulator.getWorld().installSchedule(schedule, schedule.getScheduleID());
    }

    public void defineSchedule(iSchedule schedule, String schedule_id){
        simulator.getWorld().installSchedule(schedule, schedule_id);
    }

    /** Define an exporter **/
    public void defineExporter(Exporter exporter, String exporter_id){
        simulator.getWorld().installExporter(exporter, exporter_id);
    }

    /** Define an exporter with a given file name **/
    public void defineExporter(Exporter exporter, String file_path, String exporter_id){
        simulator.getWorld().installExporter(exporter, file_path, exporter_id);
    }

    /** Define the results directory **/
    public void defineResultsDirectory(String results_dir){
        SimbioticsConfig.results_dir = results_dir;
    }

    /** Define population of cells **/
    public void definePopulation(String cell_id, int num_of_cells){
        simulator.getWorld().installPopulation(cell_id, num_of_cells);
    }

    /** Define population of cells by an encoding **/
    public void definePopulation(PopulationEncoding population_encoding){
        for(iEncoding instance : population_encoding.getInstances().values())
            defineCellFromEncoding((CellEncoding)instance);
    }
    public void definePopulation(String cell_type, PopulationEncoding population_encoding){
        for(iEncoding instance : population_encoding.getInstances().values())
            defineCellFromEncoding(cell_type, (CellEncoding)instance);
    }

    /** Define population of cells randomly distributed within a circle **/
    public void definePopulationInCircle(Pair<String, Integer> population, Pair<Double, Double[]> circle){
        for(int i = 0; i < population.getValue(); i++){

            //Pick two random numbers in the max_range (0, 1), namely a and b. If b < a, swap them. Your point is (b*R*cos(2*pi*a/b), b*R*sin(2*pi*a/b)).
            double a = Math.random();
            double b = Math.random();
            double r = circle.getKey();

            if(b < a){
                double temp = a;
                a = b;
                b = temp;
            }

            double x = (b * r * Math.cos(2 * Math.PI * (a / b)));
            double z = (b * r * Math.sin(2 * Math.PI * (a / b)));
            double y = simulator.getWorld().getPhysicsSolver().getPlane();
            defineCellAtPosition(population.getKey(), new double[]{x, y, z});
        }
    }

    /** Define population of cells randomly distributed within a circle **/
    public void definePopulationInCircleNoOverlaps(Pair<String, Integer> population, Pair<Double, Double[]> circle, double margin){
        Axis axis = Axis.Y;
        for(int i = 0; i < population.getValue(); i++){

            double[] position = {0.0, 0.0, 0.0};
            while(overlapsAnotherCell(position, margin))
                position = Maths.generateRandomPositionInCircle(new Pair(axis, circle.getValue()[axis.ordinal()]), circle.getKey());
            defineCellAtPosition(population.getKey(), position);
        }
    }

    public boolean overlapsAnotherCell(double[] position, double margin){
        for(double[] taken_position : World.getInstance().getCellsInitial().keySet()){
            if(Matrix.norm(World.getInstance().getShortestVectorBetween(position, taken_position)) < margin)
                return true;
        }
        return false;
    }

    /** Define a given cell species_list at a given position **/
    public void defineCellFromEncoding(CellEncoding cell_encoding){
        simulator.getWorld().installCellFromEncoding(cell_encoding);
    }
    public void defineCellFromEncoding(String cell_type, CellEncoding cell_encoding){
        simulator.getWorld().installCellFromEncoding(cell_encoding, cell_type);
    }

    /** Define a given cell species_list at a given position **/
    public void defineCellAtPosition(String cell_id, double[] position){
        simulator.getWorld().installCellAtPosition(cell_id, position);
    }

    /** Define a given cell species_list at a given position with a name **/
    public void defineCellAtPosition(String cell_id, double[] position, String cell_name){
        simulator.getWorld().installCellAtPosition(cell_id, position, cell_name);
    }

    /** Clear all defined cells **/
    public void clearAllCells(){
        simulator.getWorld().clearInitialCellContainers();
    }

    /** Clear defined cells at positions **/
    public void clearCellsInitial(){
        simulator.getWorld().clearCellsInitial();
    }

    /** Clear defined cell populations **/
    public void clearCellPopulations() {
        simulator.getWorld().clearCellPopulations();
    }

    /** Clear defined cell population by ID **/
    public void clearCellPopulation(String cellID){
        simulator.getWorld().clearCellPopulation(cellID);
    }

    /** Clear defined cell from a specific povray **/
    public void clearCellAtPosition(double[] position){
        simulator.getWorld().clearCellAtPosition(position);
    }

    /** Install a new drawer **/
    public void defineDrawer(Drawer drawer){
        defineDrawer("standard_gui", drawer);
    }
    public void defineDrawer(Drawer drawer, String drawer_id){
        defineDrawer("standard_gui", drawer);
        drawer.setDrawerId(drawer_id);
    }
    public void defineDrawer(Drawer drawer, boolean draw){
        defineDrawer("standard_gui", drawer);
        drawer.setActive(draw);
    }
    public void defineDrawer(String frame_id, Drawer drawer){
        GUIManager.getInstance().frame_builders.get(frame_id).installDrawer(drawer);
    }
    public ArrayList<Drawer> getDrawers(){
        if(GUIFrame.current == null)
            return new ArrayList<>();
        return GUIFrame.getCurrent().drawers_applied;
    }

    /** Set the simulator associated with this model **/
    public void setSimulator(Simulator simulator){
        this.simulator = simulator;
        this.simulator.defineModel(this);
    }

    /** Get a device which has been defined **/
    public iDevice getDevice(String device_key){
        return simulator.getWorld().getDevice(device_key);
    }

    /** Get a device which has been defined with its type casted **/
    public <T> T getDeviceCasted(String device_key){
        return (T)simulator.getWorld().getDevice(device_key);
    }

    /** Get a device which has been defined **/
    public iExporter getExporter(String exporter_key){
        return simulator.getWorld().getExporter(exporter_key);
    }

    /** Get a device which has been defined with its type casted **/
    public <T> T getExporterCasted(String exporter_key){
        return (T)simulator.getWorld().getExporter(exporter_key);
    }

    /** Get a cell by its name **/
    public iAgent getCell(String cell_name){ return simulator.getWorld().getCell(cell_name); }

    /** Get a cell template which has been type casted **/
    public iCellSpecies getCellTemplate(String cell_template_id){
        return simulator.getWorld().getCellTemplate(cell_template_id);
    }

    /** Get a chemical source **/
    public iChemicalInterface getChemicalSource(String chemical_interface_id){
        return simulator.getWorld().getChemicalInterface(chemical_interface_id);
    }

    /** Get a cell module by its key **/
    public iBehaviour getBehaviour(String module_id){
        return simulator.getWorld().getCellBehaviour(module_id);
    }

    /** Get the physical system instance of the world **/
    public PhysicsSolver getPhysics(){
        return World.getInstance().getPhysicsSolver();
    }

    /** Get the model's simulator **/
    public Simulator getSimulator(){
        return simulator;
    }

    /** Parse any buffered parameter_map **/
    public void parseParameters(){
        if(ParameterParser.parameter_map == null)
            return;

        for(Map.Entry<String, String> parameter : ParameterParser.parameter_map.entrySet()){
            try{
                installBufferedParameter(parameter.getKey(), parameter.getValue());
            }catch(NoSuchFieldException e){
                e.printStackTrace();
            }catch(IllegalAccessException e){
                e.printStackTrace();
            }
        }
        System.out.println();
    }

    /** Use reflection to set a field in this model to one of the buffered parameter_map **/
    public void installBufferedParameter(String key, String value) throws NoSuchFieldException, IllegalAccessException {
        Field field = null;
        try{
            field = this.getClass().getField(key);
        }catch(NoSuchFieldException e){
            System.out.println("Model.installBufferedParameter() Warning! The parameter ["+key+"] does not exist in the java model (or maybe its visibility is protected/private).");
        }
        if(field == null)
            return;

        field.setAccessible(true);
        Type field_type = field.getType();

        System.out.println("\tInstalled buffered parameter : [" + key + " = " + value + "] [type: " + field_type + "]");

        if(field_type == double.class)
            field.set(this, Double.parseDouble(value));
        else if(field_type == int.class)
            field.set(this, Integer.parseInt(value));
        else if(field_type == boolean.class)
            field.set(this, Boolean.parseBoolean(value));
        else if(field.getType().isEnum())
            field.set(this, Enum.valueOf(field.getType().asSubclass(Enum.class), value));
        else
            field.set(this, value);
    }

    public void saveToJSON(String json_file_name){
        try{
            String json_data = JSONBuilder.generateJSONFromModel();
            System.out.println("Model.saveToJSON() : Successfully saved model to [" + json_file_name + "]");
            FileManager.exportJSON(json_file_name, json_data);
        }catch(Exception e){
            System.out.println("\n\n=-----------------------------------------------------------=\nModel.saveToJSON() : Error! There was a problem saving the model data - see error below:\n\n");
            e.printStackTrace();
        }
    }


}

