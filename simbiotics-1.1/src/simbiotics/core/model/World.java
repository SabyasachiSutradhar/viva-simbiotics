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

import cx3dp.physics.diffusion.AbstractDiffusionNode;
import cx3dp.physics.diffusion.DiffusionNode;
import cx3dp.physics.diffusion.DiffusionNodeManager;
import cx3dp.simulation.SimulationState;
import cx3dp.spacialOrganisation.*;
import cx3dp.utilities.ArrayAccessHashTable;
import cx3dp.utilities.HashT;
import cx3dp.utilities.Matrix;
import cx3dp.utilities.serialisation.CustomSerializable;
import simbiotics.core.objects.BindingSite;
import simbiotics.library.agents.Cell;
import simbiotics.plugs.base.*;
import simbiotics.library.chemistry.Chemical;
import simbiotics.core.engine.Library;
import simbiotics.core.boundaries.BoundaryCondition;
import simbiotics.plugs.interfaces.iSurfaceProperty;
import simbiotics.utils.orientation.Axis;
import simbiotics.utils.orientation.AxisFace;
import simbiotics.library.links.triggers.base.Action;
import simbiotics.library.links.triggers.base.Condition;
import simbiotics.library.links.triggers.base.TriggerManager;
import simbiotics.library.structures.ChemicalFlux;
import simbiotics.library.interactions.SpecificInteraction;
import simbiotics.core.objects.PhysicalNode;
import simbiotics.plugs.interfaces.iBody;
import simbiotics.core.solvers.CollisionSolver;
import simbiotics.core.solvers.DiffusionSolver;
import simbiotics.core.solvers.PhysicsSolver;
import simbiotics.plugs.interfaces.*;
import simbiotics.library.morphologies.CapsularBody;
import simbiotics.plugs.interfaces.iInstaller;
import simbiotics.library.boundaries.InactiveBoundary;
import simbiotics.library.boundaries.SolidBoundary;
import simbiotics.core.engine.Constants;
import simbiotics.utils.maths.Maths;
import simbiotics.library.structures.Pair;
import simbiotics.utils.tools.BondInstaller;
import simbiotics.utils.tools.Units;
import simbiotics.utils.tools.model_encoding.CellEncoding;
import simbiotics.plugs.interfaces.iEncoding;

import java.awt.*;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.Serializable;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.locks.Lock;
import java.util.concurrent.locks.ReentrantLock;

import static cx3dp.utilities.Matrix.norm;

public class World implements Serializable, CustomSerializable {
	private static final long serialVersionUID = -6624191372939496803L;

	/** Model this world is associated with **/
	private Model model;

	/** Root SpatialOrganisationNode **/
	private SpaceNodeFacade initial_node;

	/** Systems **/
	public PhysicsSolver physics_solver;
	public DiffusionSolver diffusion_solver;
	public CollisionSolver collision_solver;

	/** Instances **/
	public ArrayAccessHashTable physical_node_list = new ArrayAccessHashTable();
	public HashT<Long, Geometry> geometry_map = new HashT<>();
	public ArrayList<iAgent> cell_list = new ArrayList<>();
	private ArrayList<Agent> agent_list = new ArrayList<Agent>();

	/** Libraries **/
	private HashT<String, Chemical> chemicals = new HashT<String, Chemical>();
	private HashT<String, Chemical> diffusable_chemicals = new HashT<String, Chemical>();
	private HashT<String, iReaction> reactions = new HashT<String, iReaction>();
	private HashT<String, BindingSite> binding_sites = new HashT<String, BindingSite>();
	private HashT<String, iInteraction> interactions = new HashT<String, iInteraction>();
	private HashT<String, iInteractionMechanism> interaction_mechanisms = new HashT<String, iInteractionMechanism>();
	private HashT<String, iTransportMechanism> transport_mechanisms = new HashT<String, iTransportMechanism>();
	private HashT<String, iSurfaceProperty> surface_properties = new HashT<String, iSurfaceProperty>();
	private HashT<String, iMorphology> morphologies = new HashT<String, iMorphology>();
	private HashT<String, iCellSpecies> cell_species = new HashT<String, iCellSpecies>();
	private HashT<String, iBehaviour> cell_modules = new HashT<String, iBehaviour>();
	private HashT<String, iDevice> devices = new HashT<String, iDevice>();
	private HashT<String, Action> action_functions = new HashT<String, Action>();
	private HashT<String, Condition> condition_functions = new HashT<String, Condition>();
	private Hashtable<String, Color> cell_species_colours = new Hashtable<String, Color>();
	public HashT<String, iAgent> tracked_cells = new HashT<>();
	private HashMap<String, Integer> populations_initial = new HashMap<>();
	public HashMap<double[], String> cells_initial = new HashMap<>();
	public HashMap<double[], iEncoding> cells_initial_encoding = new HashMap<>();
	public HashMap<double[], String> cells_tracked = new HashMap<>();
	private HashT<String, iExporter> exporters = new HashT<>();
	private HashT<String, iSchedule> schdules = new HashT<>();
	private BoundaryCondition[][] boundary_conditions = new BoundaryCondition[3][2];
	private HashT<String, iChemicalInterface> chemical_interfaces;
	private HashT<String, iSpawner> spawners;
	private HashT<String, iLink> links;
	private HashT<String, iState> states;

	/** ID counters **/
	private AtomicInteger cell_id_counter = new AtomicInteger(0);
	private AtomicInteger physical_bond_counter = new AtomicInteger(0);
	private AtomicLong diffusion_node_counter = new AtomicLong(0);
	private AtomicLong command_counter = new AtomicLong(0);

	/** Lock for node list (remove?) **/
	private Lock node_list_lock = new ReentrantLock();

	static Random random = new Random();
	public double time_step;

	/** World temperature **/
	// note: temperature is not integrated
	public double temperature = 10;
	public double getTemperature(){
		return temperature;
	}
	public void setTemperature(double temperature){
		this.temperature = temperature;
	}


	public ArrayList<Pair<Agent, String>> behaviours_to_add = new ArrayList<>();
	public ArrayList<Pair<Agent, String>> behaviours_to_remove = new ArrayList<>();

	public void addBehaviourToAgent(iAgent agent, String behaviour_id){
		synchronized(behaviours_to_add){
			behaviours_to_add.add(new Pair(agent, behaviour_id));
		}
	}

	public void removeBehaviourFromAgent(iAgent agent, String behaviour_id){
		synchronized(behaviours_to_remove){
			behaviours_to_remove.add(new Pair(agent, behaviour_id));
		}
	}

	public void addRemoveBehaviours(){
		synchronized(behaviours_to_add){
			for(Pair<Agent, String> to_add : behaviours_to_add)
				if(!to_add.getKey().getCellModulesMap().keySet().contains(to_add.getValue()))
					to_add.getKey().installCellBehaviour(to_add.getValue(), World.getInstance().getCellBehaviour(to_add.getValue()).getCopy());
			behaviours_to_add.clear();
			behaviours_to_add = new ArrayList<>();
		}
		synchronized(behaviours_to_remove){
			for(Pair<Agent, String> to_remove : behaviours_to_remove)
				to_remove.getKey().removeCellModule(to_remove.getValue());
			behaviours_to_remove.clear();
			behaviours_to_remove = new ArrayList<>();
		}
	}

	public HashMap<String, iInitialCondition> initial_conditions;
	public HashMap<Pair<String, double[]>, Double> initial_concentrations;
	public HashMap<Pair<String, double[]>, Double> initial_amounts;

	public void installInitialCondition(String initial_id, iInitialCondition initial_condition){
		if(initial_conditions == null)
			initial_conditions = new HashMap<>();
		initial_conditions.put(initial_id, initial_condition);
		initial_condition.setID(initial_id);
	}

	public HashMap<String, iInitialCondition> getInitialConditions(){
		if(initial_conditions == null)
			initial_conditions = new HashMap<>();
		return initial_conditions;
	}

	public iInitialCondition getInitialCondition(String initial_id){
		return initial_conditions.get(initial_id);
	}

	public void runInitialConditions(){
		if(initial_conditions == null)
			return;

		ArrayList<iInitialCondition> sorted = getSortedInitialConditions();
		for(iInitialCondition initial_condition : sorted)
			if(initial_condition.isOn())
				initial_condition.run(this);
	}

	public ArrayList<iInitialCondition> getSortedInitialConditions(){
		ArrayList<iInitialCondition> sorted = new ArrayList<>();
		for(Map.Entry<String, iInitialCondition> initial_condition : initial_conditions.entrySet())
			if(initial_condition.getValue().getKey().contains("population"))
				sorted.add(initial_condition.getValue());

		for(Map.Entry<String, iInitialCondition> initial_condition : initial_conditions.entrySet())
			if(initial_condition.getValue().getKey().contains("cell_position"))
				sorted.add(initial_condition.getValue());

		for(Map.Entry<String, iInitialCondition> initial_condition : initial_conditions.entrySet())
			if(initial_condition.getValue().getKey().contains("chemical"))
				sorted.add(initial_condition.getValue());

		for(Map.Entry<String, iInitialCondition> initial_condition : initial_conditions.entrySet())
			if(!sorted.contains(initial_condition.getValue()))
				sorted.add(initial_condition.getValue());

		return sorted;
	}



	public void installInitialChemicalConcentration(double[] position, Pair<String, Double> concentration_data){
		if(initial_concentrations == null)
			initial_concentrations = new HashMap<>();

		Pair chemical_id_and_position = new Pair(concentration_data.getKey(), position);
		Double concentration = concentration_data.getValue();
		initial_concentrations.put(chemical_id_and_position, concentration);
	}

	public void installInitialChemicalQuantity(double[] position, Pair<String, Double> amount_data){
		if(initial_amounts == null)
			initial_amounts = new HashMap<>();

		Pair chemical_id_and_position = new Pair(amount_data.getKey(), position);
		Double amount = amount_data.getValue();
		initial_concentrations.put(chemical_id_and_position, amount);
	}


	/** Define a link **/
	public void installLink(iLink link, String link_id){
		if(links == null)
			links = new HashT<>();
		links.put(link_id, link);
		link.setLinkId(link_id);
	}

	/** Define a state **/
	public void installState(iState state, String state_id){
		if(states == null)
			states = new HashT<>();
		states.put(state_id, state);
		state.setStateId(state_id);
	}

	public HashT<String, iLink> getLinks(){
		return links;
	}
	public HashT<String, iState> getStates(){
		if(states == null)
			return new HashT<>();
		return states;
	}

	public double initial_velocity;
	public double initial_velocity_variation;

	public void setInitialVelocity(double velocity, double velocity_variation){
		initial_velocity = velocity;
		initial_velocity_variation = velocity_variation;
	}

	public void installSchedule(iSchedule auxiliary, String auxiliary_id){
		schdules.put(auxiliary_id, auxiliary);
		auxiliary.setScheduleID(auxiliary_id);
	}

	public void runSchedules(){
		for(iSchedule auxiliary : schdules.values())
			auxiliary.run();
	}

	public HashMap<String, iSchedule> getSchedules(){
		return schdules;
	}



	public HashMap<String, iInstaller> installers;

	public void addInstaller(String installer_id, iInstaller installer){
		if(installers == null)
			installers = new HashMap<>();
		installers.put(installer_id, installer);
	}

	public void define(String definition_id, Object definition){

	}



	////////////////////////////////////////////////////////////////////////
	////////////////	Singleton Pattern 				////////////////////
	////////////////////////////////////////////////////////////////////////

	private static World instance = null;
	public static World getInstance(){
		if(instance == null)
			instance = new World();
		return instance;
	}

	public World(){
		spawners = new HashT<>();
		spawners.put("individual_species", new SpeciesSpawner());
		spawners.put("composite_species", new CompositeSpeciesSpawner());
	}



	////////////////////////////////////////////////////////////////////////
	////////////////	Step (iteration update) 		////////////////////
	////////////////////////////////////////////////////////////////////////

	/** Pause the simulation for the given amount of time (ms) **/
	public static void pause(int time){
		try{
			Thread.sleep(time);
		}catch(Exception e){}
	}

	public void step(){
		TriggerManager.run();
		runDevices();
		runExporters();
		runChemicalSources();
		runSchedules();
		addRemoveBehaviours();
	}



	////////////////////////////////////////////////////////////////////////
	////////////////	Boundary Conditions 			////////////////////
	////////////////////////////////////////////////////////////////////////

	public BoundaryCondition[][] getBoundaryConditions(){
		return boundary_conditions;
	}

	public void setBoundaryConditions(BoundaryCondition[][] boundary_conditions){
		this.boundary_conditions = boundary_conditions;
	}

	public void installBoundary(Axis axis, BoundaryCondition boundary_condition){
		BoundaryCondition boundary_condition_min = boundary_condition;
		BoundaryCondition boundary_condition_max = boundary_condition.getCopy();
		boundary_conditions[axis.ordinal()][0] = boundary_condition_min;
		boundary_conditions[axis.ordinal()][1] = boundary_condition_max;
		boundary_condition_min.setPosition(SimulationState.getLocal().min_boundary[axis.ordinal()]);
		boundary_condition_max.setPosition(SimulationState.getLocal().max_boundary[axis.ordinal()]);
		boundary_condition_min.setAxis(axis);
		boundary_condition_max.setAxis(axis);
		boundary_condition_min.setAxisFace(AxisFace.MIN);
		boundary_condition_max.setAxisFace(AxisFace.MAX);
	}
	public void installBoundary(Axis axis, AxisFace axis_face, BoundaryCondition boundary_condition){
		boundary_conditions[axis.ordinal()][axis_face.ordinal()] = boundary_condition;
		if(axis_face.equals(AxisFace.MIN))
			boundary_condition.setPosition(SimulationState.getLocal().min_boundary[axis.ordinal()]);
		else
			boundary_condition.setPosition(SimulationState.getLocal().max_boundary[axis.ordinal()]);
		boundary_condition.setAxis(axis);
		boundary_condition.setAxisFace(axis_face);
	}
	public void updateBoundaryPosition(Axis axis, AxisFace axis_face, double position){
		boundary_conditions[axis.ordinal()][axis_face.ordinal()].setPosition(position);
		if(axis_face.equals(AxisFace.MIN)) SimulationState.getLocal().min_boundary[axis.ordinal()] = position;
		if(axis_face.equals(AxisFace.MAX)) SimulationState.getLocal().max_boundary[axis.ordinal()] = position;

	}

	public BoundaryCondition[] getBoundaryConditionsForAxis(int axis_index){
		return boundary_conditions[axis_index];
	}
	public BoundaryCondition getBoundaryCondition(int axis_index, int axis_face){
		return boundary_conditions[axis_index][axis_face];
	}
	public BoundaryCondition[][] getBoundaryConditionsExcluding(int axis_index){
		BoundaryCondition[][] boundary_conditions = new BoundaryCondition[2][2];
		int n = 0;
		for(int i = 0; i < this.boundary_conditions.length; i++)
			if(i != axis_index)
				boundary_conditions[n++] = this.boundary_conditions[i];
		return boundary_conditions;
	}

	public void removeBoundary(Axis axis){
		boundary_conditions[axis.ordinal()][0] = new InactiveBoundary();
		boundary_conditions[axis.ordinal()][1] = new InactiveBoundary();
	}

	/** Set the world corners - Set the min and max boundaries for the x, y and z **/
	public void installWorldSize(double[] size){
		installWorldSize(-size[0], size[0], -size[1], size[1], -size[2], size[2]);
	}
	public void installWorldSize(double x_min, double x_max, double y_min, double y_max, double z_min, double z_max){
		boundary_conditions[0][0].setPosition(x_min);
		boundary_conditions[0][1].setPosition(x_max);
		boundary_conditions[1][0].setPosition(y_min);
		boundary_conditions[1][1].setPosition(y_max);
		boundary_conditions[2][0].setPosition(z_min);
		boundary_conditions[2][1].setPosition(z_max);
		SimulationState.getLocal().min_boundary[0] = x_min;
		SimulationState.getLocal().max_boundary[0] = x_max;
		SimulationState.getLocal().min_boundary[1] = y_min;
		SimulationState.getLocal().max_boundary[1] = y_max;
		SimulationState.getLocal().min_boundary[2] = z_min;
		SimulationState.getLocal().max_boundary[2] = z_max;
	}

	/** Load default boundary conditions **/
	public void loadDefaultBoundaryConditions(){
		BoundaryCondition[][] boundary_conditions = new BoundaryCondition[3][2];
		for(int i = 0; i < 3; i++)
			for(int j = 0; j < 2; j++)
				boundary_conditions[i][j] = new SolidBoundary(Axis.values()[i], AxisFace.values()[j]);
		setBoundaryConditions(boundary_conditions);
	}


	////////////////////////////////////////////////////////////////////////
	////////////////		Action functions			////////////////////
	////////////////////////////////////////////////////////////////////////


	public Action getAction(String action_id){
		return action_functions.get(action_id);
	}

	public void installAction(Action action, String action_id){
		action_functions.put(action_id, action);
		action.setActionId(action_id);
	}

	public HashT<String, Action> getActions(){
		return action_functions;
	}


	////////////////////////////////////////////////////////////////////////
	////////////////		Condition functions			////////////////////
	////////////////////////////////////////////////////////////////////////


	public Condition getCondition(String condition_id){
		return condition_functions.get(condition_id);
	}

	public void installCondition(Condition condition, String condition_id){
		condition_functions.put(condition_id, condition);
		condition.setConditionId(condition_id);
	}

	public HashT<String, Condition> getConditions(){
		return condition_functions;
	}

	////////////////////////////////////////////////////////////////////////
	////////////////		Devices	 					////////////////////
	////////////////////////////////////////////////////////////////////////

	/** Run the devices **/
	public void runDevices(){
		for(iDevice d : World.getInstance().getDevices().values())
			if(d.isActive())
				d.run();
	}

	/** Initialse the devices **/
	public void initialiseDevices(){
		for(iDevice d : devices.values())
			d.init(model);
		for(iSchedule d : schdules.values())
			d.init(model);
	}

	/** Get the devices (map) **/
	public HashT<String, iDevice> getDevices(){
		return devices;
	}

	/** Install a device **/
	public void installDevice(iDevice device, String device_key){
		devices.put(device_key, device);
		device.setDeviceId(device_key);
	}

	/** Get a device **/
	public iDevice getDevice(String device_key){
		return devices.get(device_key);
	}

	/** Get a device **/
	public <T> T getDeviceCasted(String device_key){
		return (T) getDevice(device_key);
	}

	/** Remove a device **/
	public void removeDevice(String device_id){
		if(devices.containsKey(device_id))
			devices.remove(device_id);
	}

	////////////////////////////////////////////////////////////////////////
	////////////////		Exporters					////////////////////
	////////////////////////////////////////////////////////////////////////

	/** Initialise the devices **/
	public void initialiseExporters(){
		for(iExporter e : exporters.values())
			e.init(model);
	}

	/** Run the devices **/
	public void runExporters(){
		for(iExporter e : World.getInstance().getExporters().values())
			e.execute();
	}

	/** Define an exporter **/
	public void installExporter(iExporter exporter, String exporter_id){
		exporters.put(exporter_id, exporter);
		exporter.setExporterId(exporter_id);
	}

	/** Define an exporter with a given file name **/
	public void installExporter(iExporter exporter, String file_path, String exporter_id){
		installExporter(exporter, exporter_id);
		exporter.setFilepath(file_path);
	}

	/** Get the exporters (map) **/
	public HashT<String, iExporter> getExporters(){
		return exporters;
	}

	/** Get an exporter by its id **/
	public iExporter getExporter(String exporter_id){
		return exporters.get(exporter_id);
	}

	/** Finish (export and close) all of the exporters **/
	public void finishExporters(){
        finishExporters(false);
	}
	public void finishExporters(boolean export_silently){
		if(!export_silently)
			System.out.println("- Working Directory: \t[" + System.getProperty("user.dir") + "]");
		for(iExporter exporter : exporters.values())
			exporter.finish(false, export_silently);
	}



	////////////////////////////////////////////////////////////////////////
	////////////////		Chemical sources 			////////////////////
	////////////////////////////////////////////////////////////////////////

	public void installChemicalInterface(iChemicalInterface chemical_interface, String chemical_interface_id){
		ArrayList<ChemicalFlux> invalid_fluxes = new ArrayList<>();

		// check all the fluxes defined for the chemical source - add those which are not diffusable to the list of invalid fluxes
		for(ChemicalFlux flux : chemical_interface.getFluxes())
			if(!World.getInstance().getChemicalMap().get(flux.getSpeciesId()).isDiffusable())
				invalid_fluxes.add(flux);

		// remove all invalid fluxes from the source
		for(ChemicalFlux flux : invalid_fluxes)
			chemical_interface.removeFlux(flux);

		if(chemical_interfaces == null)
            chemical_interfaces = new HashT<>();
		chemical_interfaces.put(chemical_interface_id, chemical_interface);
	}

	public void initialiseChemicalInterfaces(){
		if(chemical_interfaces != null)
			for(iChemicalInterface chemical_interface : chemical_interfaces.values())
				chemical_interface.init();

		if(initial_concentrations != null){
			for(Map.Entry<Pair<String, double[]>, Double> initial_concentration : initial_concentrations.entrySet()){
				String chemical_id = initial_concentration.getKey().getKey();
				double[] position = initial_concentration.getKey().getValue();
				double concentration = initial_concentration.getValue();
				if(position[0] == Double.MIN_EXPONENT && position[1] == Double.MAX_EXPONENT && position[2] == Double.MIN_EXPONENT)
					World.getInstance().setExtracellularConcentrationEverywhere(chemical_id, concentration);
				else
					World.getInstance().setExtracellularConcentration(chemical_id, concentration, position);
			}
		}

		if(initial_amounts != null){
			for(Map.Entry<Pair<String, double[]>, Double> initial_amount : initial_amounts.entrySet()){
				String chemical_id = initial_amount.getKey().getKey();
				double[] position = initial_amount.getKey().getValue();
				double concentration = initial_amount.getValue();

				if(position[0] == Double.MIN_EXPONENT && position[1] == Double.MAX_EXPONENT && position[2] == Double.MIN_EXPONENT)
					World.getInstance().setExtracellularQuantityEverywhere(chemical_id, concentration);
				else
					World.getInstance().setExtracellularQuantity(chemical_id, concentration, position);
			}
		}
	}

	public void runChemicalSources(){
        if(chemical_interfaces != null)
			for(iChemicalInterface chemical_interface : chemical_interfaces.values())
				chemical_interface.run();
	}



	////////////////////////////////////////////////////////////////////////
	////////////////			Reactions				////////////////////
	////////////////////////////////////////////////////////////////////////

	public void defineReaction(iReaction reaction, String reaction_id){
		if(reactions == null)
			reactions = new HashT<>();
		reactions.put(reaction_id, reaction);
	}

	public iReaction getReaction(String reaction_id){
		return reactions.get(reaction_id);
	}

	public Collection<iReaction> getReactions(){
		return reactions.values();
	}
	/*public void initialiseReactions(){
		if(reactions == null) return;
		for(iReaction reaction : reactions.values())
			//reactions.init();
	}

	public void runReactions(){
		if(reactions == null) return;
		for(iReaction reaction : reactions.values())
			//reaction.run();
	}*/



	////////////////////////////////////////////////////////////////////////
	////////////////		Utility						////////////////////
	////////////////////////////////////////////////////////////////////////


	/** Remove all the objects in the simulation **/
	public void clearAll(){
		cell_list = new ArrayList<>();
		physical_node_list = new ArrayAccessHashTable();
		chemicals.clear();
		initial_node = null;


		/** Model this world is associated with **/
		model = null;

		/** Root SpatialOrganisationNode **/
		initial_node = null;

		/** Systems **/
		physics_solver = null;
		diffusion_solver = null;
		collision_solver = null;

		/** Instances **/
		physical_node_list = new ArrayAccessHashTable();
		geometry_map = new HashT<>();
		cell_list = new ArrayList<>();
		agent_list = new ArrayList<Agent>();

		/** Libraries **/
		chemicals = new HashT<String, Chemical>();
		diffusable_chemicals = new HashT<String, Chemical>();
		reactions = new HashT<String, iReaction>();
		binding_sites = new HashT<String, BindingSite>();
		interactions = new HashT<String, iInteraction>();
		cell_species = new HashT<String, iCellSpecies>();
		cell_modules = new HashT<String, iBehaviour>();
		devices = new HashT<String, iDevice>();
		cell_species_colours = new Hashtable<String, Color>();
		tracked_cells = new HashT<>();
		populations_initial = new HashMap<>();
		cells_initial = new HashMap<>();
		cells_initial_encoding = new HashMap<>();
		cells_tracked = new HashMap<>();
		exporters = new HashT<>();
		schdules = new HashT<>();
		boundary_conditions = new BoundaryCondition[3][2];
		chemical_interfaces = null;

		/** ID counters **/
		cell_id_counter = new AtomicInteger(0);
		physical_bond_counter = new AtomicInteger(0);
		diffusion_node_counter = new AtomicLong(0);
		command_counter = new AtomicLong(0);

		/** Lock for node list (remove?) **/
		node_list_lock = new ReentrantLock();
	}

	/** Clean the simulation **/
	public void clean(){
		/*ArrayAccessHashTable new_list = new ArrayAccessHashTable();

		int list_size = physical_node_list.size();

		for(int i = 0; i < list_size; i++){
			PhysicalNode n = physical_node_list.get(i);
			if(n == null){
				System.out.println("World.clean() : Removed a cell!");
				continue;
			}
			new_list.put(n.getSoNode().getID(), n);
		}

		physical_node_list = new_list;*/
	}



	////////////////////////////////////////////////////////////////////////
	////////////////		Model						////////////////////
	////////////////////////////////////////////////////////////////////////

	public void setModel(Model model){
		this.model = model;
	}
	public Model getModel(){
		return model;
	}



	////////////////////////////////////////////////////////////////////////
	////////////////		Time						////////////////////
	////////////////////////////////////////////////////////////////////////

	public double getWorldTime(){
		return SimulationState.getLocal().simulation_time;
	}
	public void setWorldTime(double simulationTime){
		SimulationState.getLocal().simulation_time = simulationTime;
	}
	public void increaseWorldTime(double dt){
		//SimulationState.getLocal().simulation_time += dt;
		SimulationState.getLocal().simulation_time = (SimulationState.getLocal().stage_counter * dt);
	}
	public void resetTime(){
		SimulationState.getLocal().simulation_time = 0.0;
	}



	////////////////////////////////////////////////////////////////////////
	////////////////		Systems						////////////////////
	////////////////////////////////////////////////////////////////////////

	/** Physical system **/
	public boolean hasPhysicsSolver(){
		return physics_solver != null;
	}
	public void installPhysicsSolver(PhysicsSolver physics_solver){
		this.physics_solver = physics_solver;
	}
	public PhysicsSolver installPhysicsSolverInto(Geometry geometry){
		return physics_solver.installInto(geometry);
	}
	public PhysicsSolver getPhysicsSolver(){
		return physics_solver;
	}

	/** Collision system **/
	public boolean hasCollisionSolver(){
		return collision_solver != null;
	}
	public void installCollisionSolver(CollisionSolver collision_solver){
		this.collision_solver = collision_solver;
	}
	public CollisionSolver installCollisionSolverInto(Geometry geometry){
		return collision_solver.installInto(geometry);
	}
	public CollisionSolver getCollisionSolver(){
		return collision_solver;
	}

	/** Diffusion system **/
	public boolean hasDiffusionSolver(){
		return diffusion_solver != null;
	}
	public void installDiffusionSolver(DiffusionSolver diffusion_solver){
		this.diffusion_solver = diffusion_solver;
	}
	public DiffusionSolver installDiffusionSolverInto(DiffusionNode diffusion_node){
		if(diffusion_solver == null)
			return null;
		return diffusion_solver.installInto(diffusion_node);
	}
	public DiffusionSolver getDiffusionSolver(){
		return diffusion_solver;
	}



	////////////////////////////////////////////////////////////////////////
	////////////////	Nodes, Geometry and Cell 		////////////////////
	////////////////////////////////////////////////////////////////////////

	/**
	 * Returns an instance of a class implementing SpatialOrganizationNode.
	 * If it is the first node of the simulation, it will fix the Class type of the SpatialOrganizationNode.
	 * CAUTION : NEVER call this method if there exist already SpatialOrganizationNodes in
	 * the simulation, and initialNode in World has not been instatialized : there will then be
	 * two different unconnected Delaunay
	 *
	 * @param position
	 * @param node
	 * @return
	 */
	public SpaceNodeFacade getSpatialOrganizationNodeInstance(double[] position, PhysicalNode node){
		if(initial_node == null || !initial_node.isLocal()){
			SpaceNodeFacade sn1 = SpaceNodeFacade.getInitialNode(position.clone(), node);
			initial_node = sn1;
			return sn1;
		}
		return initial_node.getNewInstance(position.clone(), node);
	}

	/** PhysicalNode **/
	public synchronized void addPhysicalNode(PhysicalNode new_node){
		if(physical_node_list.containsKey(new_node.getSoNode().getID()))
			return;
		nodeListLock();
		if(!new_node.getSoNode().isLocal())
			System.err.println("World.addPhysicalNode() : Error! not local!");
		physical_node_list.put(new_node.getSoNode().getID(), new_node);
		nodeListUnlock();
	}

	public synchronized void removePhysicalNode(PhysicalNode node_to_remove){
		nodeListLock();
		physical_node_list.remove(node_to_remove.getSoNode().getID());
		if(physical_node_list.containsKey(node_to_remove.getSoNode().getID()))
			System.err.println("World.removePhysicalNode() Removing the node (geometry) ["+node_to_remove.getSoNode().getID()+"] failed");
		nodeListUnlock();
		node_to_remove.getSoNode().remove();
	}
	public synchronized void removeCellBody(iBody body){
		for(PhysicalNode node_to_remove : body.getFullBody())
			removePhysicalNode(node_to_remove);

	}
	public synchronized ArrayAccessHashTable getPhysicalNodes(){
		return physical_node_list;
	}

	/** Geometry **/
	public synchronized void addGeometry(Geometry geometry){
		if(geometry_map.containsKey(geometry.getSoNode().getID()))
			return;

		geometry_map.put(geometry.getSoNode().getID(), geometry);
		addPhysicalNode(geometry);
	}

	public synchronized void removeGeometry(Geometry geometry){
		removeGeometry(geometry, true);
	}
	public synchronized void removeGeometry(Geometry geometry, boolean remove_node){
		geometry_map.remove(geometry.getSoNode().getID());
		if(remove_node)
			removePhysicalNode(geometry);
	}

	public synchronized Collection<Geometry> getGeometryList(){
		return geometry_map.values();
	}

	/** Cell map (soNode.id -> cell) **/
	public synchronized void addCell(iAgent new_cell){
		synchronized(cell_list){
			cell_list.add(new_cell);
			synchronized(agent_list){
				addAgent((Cell)new_cell);
			}
		}
	}

	public synchronized void removeCell(iAgent cell){
		removeCellBody(cell.getBody());
		cell_list.remove(cell);
		agent_list.remove(cell);
		geometry_map.remove(cell.getBody().getSoNode().getID());
		ObjectReference obj_ref = cell.getBody().getSoNode().getObjectRef();
		PartitionManager partition_manager = (PartitionManager)PartitionManagerResolver.I().resolve(obj_ref.partition_id);
		partition_manager.remove(obj_ref);
	}

	public synchronized ArrayList<iAgent> getCellList(){
		return cell_list;
	}

	/** Agent list **/
	public synchronized ArrayList<Agent> getAgents(){
		return agent_list;
	}

	public synchronized void addAgent(Agent agent){
		agent_list.add(agent);
	}

	/** Tracking Cells **/
	public void installTrackedCell(String cell_name, iAgent cell){
		tracked_cells.put(cell_name, cell);
	}

	public iAgent getCell(String cell_name){
		return tracked_cells.get(cell_name);
	}

	public iAgent getCellById(int cell_id){
		for(iAgent cell : cell_list)
			if(cell.getID() == cell_id)
				return cell;
		return null;
	}
    public iChemicalInterface getChemicalInterface(String chemical_source_id){
        return chemical_interfaces.get(chemical_source_id);
    }
	public HashMap<String, iChemicalInterface> getChemicalInterfaces(){
		if(chemical_interfaces == null)
			chemical_interfaces = new HashT<>();
		return chemical_interfaces;
	}
	/** Cell set of cell species_list **/
	public ArrayList<String> getCellSpecies(){
		return new ArrayList<>(cell_species.keySet());
	}

	public iCellSpecies getCellSpecies(String species_id){
		return cell_species == null ? null : cell_species.get(species_id);
	}

	////////////////////////////////////////////////////////////////////////
	////////////////	Cell species colour 			////////////////////
	////////////////////////////////////////////////////////////////////////

	public HashMap<String, Color> cell_colours = new HashMap<>();
	public Color getCellColour(String cell_type){
		return cell_colours.get(cell_type);
	}
	public void defineCellColour(String cell_type, Color colour){
		cell_colours.put(cell_type, colour);
	}
	public void defineCellColour(String cell_type, int r, int g, int b){
		cell_colours.put(cell_type, new Color(r, g, b, 255));
	}
	public void defineCellColour(String cell_type, int r, int g, int b, int a){
		cell_colours.put(cell_type, new Color(r, g, b, a));
	}



	////////////////////////////////////////////////////////////////////////
	////////////////		Cell behaviours				////////////////////
	////////////////////////////////////////////////////////////////////////

	public void defineCellSpecies(iCellSpecies cell_template){
		cell_species.put(cell_template.getId(), cell_template);
	}

	public iCellSpecies getCellTemplate(String cell_id){
		return cell_species.get(cell_id);
	}

	public void installCellBehaviour(iBehaviour module, String module_id){
		cell_modules.put(module_id, module);
		module.setBehaviourId(module_id);
	}

	public void installCellBehaviour(iBehaviour module, String module_type, String module_id){
		cell_modules.put(module_id, module);
		module.setBehaviourType(module_type);
		module.setBehaviourId(module_id);
	}

	public iBehaviour getCellBehaviour(String module_id){
		return cell_modules.get(module_id);
	}

	public HashMap<String, iBehaviour> getCellBehaviours(){
		return cell_modules;
	}

	////////////////////////////////////////////////////////////////////////
	////////////////		Interactions				////////////////////
	////////////////////////////////////////////////////////////////////////

	/** Add an interaction **/
	public void installInteraction(iInteraction interaction){
		interactions.put(interaction.getInteractionId(), interaction);
		if(interaction.getInteractionMechanism() != null)
			installInteractionMechanism(interaction.getInteractionMechanism());
	}

	/** Add an interaction mechanism **/
	public void installInteractionMechanism(iInteractionMechanism mechanism, String mechanism_id){
		interaction_mechanisms.put(mechanism_id, mechanism);
		mechanism.setMechanismId(mechanism_id);
	}
	public void installInteractionMechanism(iInteractionMechanism mechanism){
		interaction_mechanisms.put(mechanism.getMechanismId(), mechanism);
	}

	/** Add an interaction mechanism **/
	public void installTransportMechanism(iTransportMechanism mechanism){
		transport_mechanisms.put(mechanism.getMechanismId(), mechanism);
	}

	/** Add an surface property **/
	public void installSurfaceProperty(iSurfaceProperty surface_property){
		surface_properties.put(surface_property.getPropertyId(), surface_property);
	}

	/** Add an surface property **/
	public void installSurfaceProperty(iSurfaceProperty surface_property, String property_id){
		surface_properties.put(property_id, surface_property);
		surface_property.setPropertyId(property_id);
	}

	/** Add an morphology **/
	public void installMorphology(iMorphology morphology, String morphology_id){
		morphologies.put(morphology_id, morphology);
		morphology.setMorphologyId(morphology_id);
	}

	public HashMap<String, iMorphology> getMorphologies(){
		return morphologies;
	}

	/** Add an interaction **/
	public void addInteractionTemplate(SpecificInteraction interaction){
		interactions.put(interaction.getInteractionId(), interaction);
	}

	/** Remove an interaction **/
	public void removeInteraction(String id){
		interactions.remove(id);
	}

	/** Get the map of interactions **/
	public HashMap<String, iInteraction> getInteractionMap(){
		return interactions;
	}
	public HashMap<String, iInteractionMechanism> getInteractionMechanismMap(){
		return interaction_mechanisms;
	}

	public HashMap<String, iTransportMechanism> getTransportMechanismsMap(){
		return transport_mechanisms;
	}
	public HashMap<String, iSurfaceProperty> getSurfacePropertyMap(){
		return surface_properties;
	}

	/** Get the list of interactions **/
	public ArrayList<iInteraction> getInteractions(){
		ArrayList<iInteraction> list = new ArrayList<iInteraction>();
		for(Map.Entry<String, iInteraction> entry : interactions.entrySet()) list.add(entry.getValue());
		return list;
	}

	/** Get a specific interaction **/
	public iInteraction getInteraction(String id) throws NullPointerException{
		return interactions.get(id);
	}

	/** Get an interaction by its component partners **/
	public iInteraction getInteraction(BindingSite a, BindingSite b) throws NullPointerException{
		iInteraction interaction = null;
		for(iInteraction i : getInteractions()){
			if(i.consistsOf(a, b)){
				interaction = i;
				break;
			}
		}
		return interaction;
	}

	/** Get an interaction by its component partners **/
	public iInteraction getInteraction(BindingSite a, String b) throws NullPointerException{
		iInteraction interaction = null;
		for(iInteraction i : getInteractions()){
			if(i.consistsOf(a, b)){
				interaction = i;
				break;
			}
		}
		return interaction;
	}

	/** Get a specific interaction which is type casted **/
	public <T> T getInteractionCasted(String id) throws ClassCastException, NullPointerException{
		return (T) interactions.get(id);
	}

	/** Removes all of the interactions **/
	public void cleanAllInteractions(){
		interactions.clear();
	}

	/** Returns true if an interaction between the two partners exists **/
	public boolean interactionExists(BindingSite a, BindingSite b){
		for(iInteraction i : getInteractions())
			if(i.consistsOf(a, b))
				return true;
		return false;
	}


	////////////////////////////////////////////////////////////////////////
	////////////////	Binding sites					////////////////////
	////////////////////////////////////////////////////////////////////////

	public void installBindingSite(BindingSite surface_structure){
		binding_sites.put(surface_structure.getSiteId(), surface_structure);
	}

	public BindingSite bindingSiteInstance(String id){
		BindingSite binding_site = binding_sites.get(id);
		if(binding_site == null){
			binding_site = new BindingSite(id, true);
			binding_sites.put(id, binding_site);
		}
		return binding_site.getCopy();
	}


	////////////////////////////////////////////////////////////////////////
	////////////////	Define the species populations	////////////////////
	////////////////////////////////////////////////////////////////////////

	/**
	 *  Define population of agent_list
	 **/
	public void installPopulation(String cell_id, int num_of_cells){
		populations_initial.put(cell_id, num_of_cells);
	}

	/** Define a given cell species_list at a given povray **/
	public void installCellAtPosition(String cell_id, double[] position){
		cells_initial.put(position, cell_id);
	}

	/** Define a given cell species_list at a given povray **/
	public void installCellFromEncoding(iEncoding cell_encoding){
		cells_initial.put((double[]) cell_encoding.getData("position"), (String) cell_encoding.getData("cell_type"));
		cells_initial_encoding.put((double[]) cell_encoding.getData("position"), cell_encoding);
	}
	public void installCellFromEncoding(iEncoding cell_encoding, String cell_type){
		cells_initial.put((double[]) cell_encoding.getData("position"), cell_type);
		cells_initial_encoding.put((double[]) cell_encoding.getData("position"), cell_encoding);
	}

	/** Define a given cell species_list at a given povray with a name **/
	public void installCellAtPosition(String cell_id, double[] position, String cell_name){
		cells_initial.put(position, cell_id);
		cells_tracked.put(position, cell_name);
	}

	/** Clear defined cell populations **/
	public void clearCellPopulations(){
		populations_initial.clear();
	}

	/** Clear defined cell population by ID **/
	public void clearCellPopulation(String cellID){
		populations_initial.remove(cellID);
	}

	/** Clear definied cell from a specific povray **/
	public void clearCellAtPosition(double[] position){
		cells_initial.remove(position);
		if(cells_tracked.containsKey(position))
			cells_tracked.remove(position);
	}

	/** Clear all defined agent_list**/
	public void clearInitialCellContainers(){
		clearCellPopulations();
		clearCellsInitial();
	}

	/** Clear defined agent_list at positions **/
	public void clearCellsInitial(){
		cells_initial.clear();
	}

	////////////////////////////////////////////////////////////////////////
	////////////	Apply encoded cells to simbiotics state ////////////////
	////////////////////////////////////////////////////////////////////////

	public void applyEncodings(){
		for(Map.Entry<double[], iEncoding> encoding_entry : cells_initial_encoding.entrySet())
			applyEncoding(encoding_entry.getKey(), encoding_entry.getValue());
	}

	public void applyEncoding(double[] position, iEncoding encoding){
		for(Geometry geometry : getGeometryList())
			if(Maths.areEquivalent(geometry.getSoNodePosition(), position))
				decode(geometry, encoding);
	}

	public void decode(Geometry geometry, iEncoding encoding){
		Agent agent = geometry.getAgent();
		String body_type = agent.getBody().getBodyType();

		if(!body_type.equals("singular")){
			double length = encoding.<Double> getData("length");
			CapsularBody capsule = (CapsularBody) geometry.getAgent().getBody();
			capsule.setBirthLength(length);
			capsule.setLength(length);
			capsule.spine_bond.forceRestingLength(length);

			Geometry parent = capsule.parent_geometry;
			Geometry other = capsule.second_geometry;

			double[] line = Matrix.subtract(parent.getSoNodePosition(), other.getSoNodePosition());
			double line_length = Matrix.norm(line);
			double[] line_direction = Matrix.normalize(line);

			double extension = (length - line_length) / 2;
			double[] shift_parent = Matrix.scalarMult(extension, line_direction);
			double[] shift_other = Matrix.scalarMult(extension, Maths.negativeMatrix(line_direction));

			parent.getSoNode().setPosition(Matrix.add(parent.getSoNodePosition(), shift_parent));
			other.getSoNode().setPosition(Matrix.add(other.getSoNodePosition(), shift_other));



		}
	}

	////////////////////////////////////////////////////////////////////////
	////////////////	Spawn the species populations	////////////////////
	////////////////////////////////////////////////////////////////////////

	/** Generate the defined initial populations of agent_list **/
	public void spawnPopulations(){
		for(Map.Entry<String, Integer> population : populations_initial.entrySet())
			spawnCells(population.getKey(), population.getValue());
		for(Map.Entry<double[], String> cell : cells_initial.entrySet())
			spawnCell(cell.getValue(), cell.getKey());
	}

	/** Generate a population of agent_list **/
	public void spawnCells(String cell_id, int num_of_cells){
		for(int i = 0; i < num_of_cells; i++)
			spawnCell(cell_id);
	}

	/** Generate a cell at a random position **/
	public void spawnCell(String cell_id){
		spawnCell(cell_id, generateRandomFreePosition());
	}

	/** Generate a cell at a given position **/
	public iAgent spawnCell(String cell_type, double[] position){
		return spawnCell(cell_type, position, false);
	}
	public iAgent spawnCell(String cell_type, double[] position, boolean random_orientation){

		if(physics_solver.is2D())
			position[physics_solver.getAxis().ordinal()] = physics_solver.getPlane();

		// get the cell template (species definition)
		iCellSpecies cell_template = getCellTemplate(cell_type);
		if(cell_template == null){
			System.err.println("World.spawnCell() : Error! There is no species definition for ["+cell_type+"]");
			return null;
		}
		iSpawner spawner = spawners.get(cell_template.getType());
		return spawner.spawnCell(cell_template, position, random_orientation);
	}

	/** Generate a cell from an encoding **/
	public iAgent spawnCell(String cell_type, CellEncoding encoding){

		// get the cell template (species definition)
		iCellSpecies cell_template = getCellTemplate(cell_type);
		if(cell_template == null){
			System.err.println("World.spawnCell() : Error! There is no species definition for ["+cell_type+"]");
			return null;
		}
		iSpawner spawner = spawners.get(cell_template.getType());
		return spawner.spawnCell(cell_template, encoding);
	}

	public double[] generateRandomFreePosition(){
		double[] boundary_ranges = SimulationState.getLocal().max_boundary;
		double[] position = Maths.get3DPosition(boundary_ranges, Constants.get("SPAWN_BOUNDARY_MARGIN"));
		if(World.getInstance().getPhysicsSolver().is2D())
			position[1] = 0.0;
		while(overlapsAnotherCell(position, Constants.get("SPACE_BETWEEN_CELLS"))){
			position = Maths.get3DPosition(boundary_ranges, Constants.get("SPAWN_BOUNDARY_MARGIN"));
			if(World.getInstance().getPhysicsSolver().is2D())
				position[1] = 0.0;
		}
		return position;
	}

	public double[] generateRandomFreePositionWithin(double[] zone_position, double[] zone_area){
		double[] boundary_ranges = new double[]{zone_position[0]+zone_area[0]/2, zone_position[1]+zone_area[1]/2, zone_position[2]+zone_area[2]/2};
		double[] position = Maths.get3DPosition(boundary_ranges);
		if(World.getInstance().getPhysicsSolver().is2D())
			position[1] = 0.0;
		while(overlapsAnotherCell(position, Constants.get("SPACE_BETWEEN_CELLS"))){
			position = Maths.get3DPosition(boundary_ranges);
			if(World.getInstance().getPhysicsSolver().is2D())
				position[1] = 0.0;
		}
		return position;
	}

	/** Checks if a given position and a margin around it overlap with any existing cells **/
	public boolean overlapsAnotherCell(double[] position, double margin){
		for(Geometry existing_geometry : World.getInstance().getGeometryList())
			if(Matrix.norm(World.getInstance().getShortestVectorBetween(position, existing_geometry.getMassLocation())) < margin)
				return true;
		return false;
	}

	/** Generate a random velocity (for a cells initial state) **/
	public double[] generateInitialVelocity(){
		return Matrix.scalarMult(initial_velocity - (initial_velocity_variation) + (2 * Math.random() * initial_velocity_variation), Maths.randomUnitVector());
	}


	////////////////////////////////////////////////////////////////////////
	////////////////	Distance calculations			////////////////////
	////////////////////////////////////////////////////////////////////////

	public double[] getShortestVectorBetween(Geometry g1, Geometry g2){
		return getShortestVectorBetween(g1.getMassLocation(), g2.getMassLocation());
	}

	public double[] getShortestVectorBetween(double[] location_a, double[] location_b){

		// get the line between the points (axis of force)
		double[] line = Matrix.subtract(location_a, location_b);

		// correct the line vector to accommodate for the boundaries
		double[] world_max = World.getInstance().getMaxBounds();
		for(int i = 0; i < line.length; i++)
			if(Math.abs(line[i]) > world_max[i])
				line[i] -= Math.signum(line[i]) * (world_max[i] * 2);

		return line;
	}

	public boolean wrapVectorByWorldBounds(double[] position){
		boolean performed_wrap = false;
		double[] world_max = World.getInstance().getMaxBounds();

		for(int i = 0; i < position.length; i++)
			if(Math.abs(position[i]) > world_max[i]){
				position[i] -= Math.signum(position[i]) * (world_max[i] * 2);
				performed_wrap = true;
			}

		return performed_wrap;
	}

	////////////////////////////////////////////////////////////////////////
	////////////////		Boundaries 					////////////////////
	////////////////////////////////////////////////////////////////////////


	/** Checks whether an object collided with a boundary - if it has, then store to relevant information in the geometry to deal with the collision next frame **/
	public boolean collideWithBoundary(Geometry geometry){

		// get the world bounds
		double[] max = getMaxBounds();
		double[] min = getMinBounds();

		// get the position, velocity and radius of the geometry
		double[] position = geometry.getTemporaryMassLocation(); // get 'temporary' mass location - as SoNode has not yet been updated.
		double[] velocity = geometry.getVelocity();
		double radius = geometry.getRadius();

		// create vectors to store the new position, new velocity and surface
		double[] new_position = position.clone();
		double[] new_velocity = velocity.clone();
		double[] surface_contact_point = position.clone();

		BoundaryCondition[] boundary;
		boolean check_boundary = false;
		geometry.clearBoundaryInformation();
		double margin = 0.01;
		double depth = 0;

		for(int i = 0; i < 3; i++){
			boundary = getBoundaryConditionsForAxis(i);

			// if under min
			if(boundary[0].getPosition() + radius > position[i]){
				geometry.setBoundaryInformation(boundary[0].getPropertyObject());
				surface_contact_point[i] = min[i] + margin;
				check_boundary = true;
				depth = boundary[0].getPosition() + radius - position[i];

				new_position[i] = boundary[0].calculatePositionFromBoundary(geometry, i);
				new_velocity[i] = boundary[0].calculateVelocityFromBoundary(geometry, i);
			}

			// if over max
			else if(boundary[1].getPosition() - radius < position[i]){
				geometry.setBoundaryInformation(boundary[1].getPropertyObject());
				surface_contact_point[i] = max[i] - margin;
				check_boundary = true;
				depth = boundary[1].getPosition() - radius + position[i];


				new_position[i] = boundary[1].calculatePositionFromBoundary(geometry, i);
				new_velocity[i] = boundary[1].calculateVelocityFromBoundary(geometry, i);
			}
		}

		// if the geometry collided with boundary
		if(!check_boundary)
			return false;

		// set the boundary collision location, position and velocity for the geometry
		if(geometry.collidedWithBoundary()){
			geometry.getBoundaryData().addProperty("depth", depth);
			geometry.getBoundaryData().addProperty("surface_contact_point", surface_contact_point);
		}
		geometry.setMassLocation(new_position);
		geometry.setVelocity(new_velocity);
		return true;
	}

	/** Checks if the given povray is vacant **/
	public boolean positionIsAvailable(double[] position){

		// check the position is in the bounds of the world
		if(!positionInBounds(position))
			return false;

		// check the position is vacant (not located within an existing geometry)
		if(!positionIsVacant(position))
			return false;

		return true;
	}

	/** Check if a given point is within the world bounds **/
	public boolean positionInBounds(double[] position){
		double[] max = getMaxBounds();
		double[] min = getMinBounds();

		for(int i = 0; i < 3; i++)
			if(position[i] > max[i] || position[i] < min[i])
				return false;
		return true;
	}

	/**
	 * Convert a given position such that it is in the world bounds
	 *
	 * @param position	The position to be transformed in bounds
	 * @return			The new position which is in bounds
	 */
	public double[] positionIntoBounds(double[] position){
		for(int i = 0; i < position.length; i++){
			BoundaryCondition[] boundary = getBoundaryConditionsForAxis(i);
			double max = boundary[1].getPosition();
			if(Math.abs(position[i]) > max)
				position[i] = boundary[1].wrap(position[i]);
		}
		return position;
	}


	/**
	 * Checks if a given position is vacant (that the position isn't contained by another geometry)
	 *
	 * @param position	The position to be checked
	 * @return			True if the position is vacant, false if it is contained by another geometry
	 */
	public boolean positionIsVacant(double[] position){

		// get the local partition manager
		PartitionManager partition_manager = (PartitionManager) PartitionManagerResolver.I().getByCoordinate(position);
		if(partition_manager == null){
			System.err.println("World.positionIsVacant(): can not get partition manager for position: " + position[0] + ", " + position[1] + ", " + position[2]);
			return false;
		}

		// check that no neighbouring geometry contains this point
		Collection<PhysicalNode> nodes = partition_manager.getPhysicalNodes();
		if(nodes == null){
			System.err.println("World.positionIsVacant(pos): ERROR! - PartitionManager.getPhysicalNodes returns null - position: " + Exporter.formatDoubleArray(position) + "\tPartition manager: " + partition_manager.getAddress().address + ", " + partition_manager);
			return false;
		}

		// check whether this point exists within any of the other physical nodes (geometries)
		for(PhysicalNode node : nodes){

			// if the node isn't geometric then ignore it
			if(!node.isGeometric())
				continue;

			// check if this geometry contains the position
			Geometry geometry = (Geometry) node;
			if(geometry.containsPoint(position))
				return false;

		}
		return true;
	}

	/**
	 * Checks if a given position is vacant (that the position isn't contained by another geometry)
	 *
	 * @param position	The position to be checked
	 * @return			True if the position is vacant, false if it is contained by another geometry
	 */
	public boolean positionIsVacantRadius(double[] position, double radius){

		// get the local partition manager
		PartitionManager partition_manager = (PartitionManager) PartitionManagerResolver.I().getByCoordinate(position);
		if(partition_manager == null){
			System.err.println("World.positionIsVacant(): can not get partition manager for position: " + position[0] + ", " + position[1] + ", " + position[2]);
			return false;
		}

		// check that no neighbouring geometry contains this point
		Collection<PhysicalNode> nodes = partition_manager.getPhysicalNodes();
		if(nodes == null){
			System.err.println("World.positionIsVacant(pos): ERROR! - PartitionManager.getPhysicalNodes returns null - position: " + Exporter.formatDoubleArray(position) + "\tPartition manager: " + partition_manager.getAddress().address + ", " + partition_manager);
			return false;
		}

		// check whether this point exists within any of the other physical nodes (geometries)
		for(PhysicalNode node : nodes){

			// if the node isn't geometric then ignore it
			if(!node.isGeometric())
				continue;

			// check if this geometry contains the position
			Geometry geometry = (Geometry) node;
			if(doSpheresOverlap(position, radius, geometry.getMassLocation(), geometry.getRadius()))
				return false;

		}
		return true;
	}

	/**
	 * Checks if the given position is in the world bounds
	 *
	 * @param position	The position to check
	 * @return			Returns true if the position is in the world bounds
	 */
	public boolean isInBounds(double[] position){
		double[] max = getMaxBounds();
		double[] min = getMinBounds();
		if(max[0] < position[0]) return false;
		if(max[1] < position[1]) return false;
		if(max[2] < position[2]) return false;
		if(min[0] >= position[0]) return false;
		if(min[1] >= position[1]) return false;
		if(min[2] >= position[2]) return false;
		return true;
	}



	/**
	 * Checks if the given position is in the world bounds
	 *
	 * @param position	The position to check
	 * @return			Returns true if the position is in the world bounds
	 */
	public boolean isInBoundsInternal(double[] position){
		double[] max = getMaxBounds();
		double[] min = getMinBounds();
		if(max[0] < position[0]) return false;
		if(max[1] < position[1]) return false;
		if(max[2] < position[2]) return false;
		if(min[0] > position[0]) return false;
		if(min[1] > position[1]) return false;
		if(min[2] > position[2]) return false;
		return true;
	}

	/** Checks whether two spheres overlap
	 *
	 * @param c1	Sphere 1 center point
	 * @param r1	Sphere 1 radius
	 * @param c2	Sphere 2 center point
	 * @param r2	Sphere 2 radius
	 * @return		True if overlapping, otherwise false
	 */
	public boolean doSpheresOverlap(double[] c1, double r1, double[] c2, double r2){

		// get the line between the two points
		double[] line = World.getInstance().getShortestVectorBetween(c2, c1);

		// get the distance between the two points (length of the line)
		double distance = norm(line);

		// check if they overlap
		if(r1 + r2 - distance <= 0)
			return false;

		return true;
	}

	/** Getters **/
	public double[] getMinBounds(){
		return SimulationState.getLocal().min_boundary;
	}
	public double[] getMaxBounds(){
		return SimulationState.getLocal().max_boundary;
	}
	public double getShortestMax(){
		double smallest_max = SimulationState.getLocal().max_boundary[0];
		for(int i = 0; i < 3; i++){
			double current_max = SimulationState.getLocal().max_boundary[i];
			smallest_max = smallest_max > current_max ? current_max : smallest_max;
		}
		return smallest_max;
	}
	public double getShortestMax(ArrayList<Axis> axes){
		double smallest_max = Double.MAX_VALUE;

		for(Axis axis : axes){
			double current_max = SimulationState.getLocal().max_boundary[axis.ordinal()];
			smallest_max = smallest_max > current_max ? current_max : smallest_max;
		}

		return smallest_max;
	}

	/** Get the width of the diffusion grid cells **/
	public double getGridCellSize(){
		return getGridCellSize(Axis.X);
	}

	public double[] getGridResolutionValues(){
		return new double[]{getGridCellSize(Axis.X), getGridCellSize(Axis.Y), getGridCellSize(Axis.Z)};
	}

	public double getGridCellSize(Axis axis){
		double size = World.getInstance().getMaxBounds()[axis.ordinal()] * 2;
		for(int i = 0; i < diffusion_solver.getNodeDepth(); i++)
			size /= 2;
		return size;
	}

	public double getLargestGridCellSize(){
		double largest_cell_size = SimulationState.getLocal().max_boundary[0];
		for(int i = 0; i < Axis.values().length; i++){
			double current_cell_size = getGridCellSize(Axis.values()[i]);
			largest_cell_size = largest_cell_size < current_cell_size ? current_cell_size : largest_cell_size;
		}
		return largest_cell_size;
	}
	public double getLargestGridCellSize(ArrayList<Axis> axes){
		double largest_cell_size = 0;
		for(Axis axis : axes){
			double current_cell_size = getGridCellSize(axis);
			largest_cell_size = largest_cell_size < current_cell_size ? current_cell_size : largest_cell_size;
		}
		return largest_cell_size;
	}



	////////////////////////////////////////////////////////////////////////
	////////////////		Substances 					////////////////////
	////////////////////////////////////////////////////////////////////////

	/**
	 * Get the list of intracellular_substances
	 **/
	public ArrayList<Chemical> getChemicals(){
		return new ArrayList<Chemical>(chemicals.values());
	}

	/**
	 * Get the list of substance species_list
	 **/
	public ArrayList<String> getChemicalSpecies(){
		return new ArrayList<String>(chemicals.keySet());
	}

	/**
	 * Get the list of substance species_list
	 **/
	public ArrayList<String> getDiffusableSubstanceSpecies(){
		return new ArrayList<String>(diffusable_chemicals.keySet());
	}

	/**
	 * Get substance map
	 **/
	public HashT<String, Chemical> getChemicalMap(){
		return chemicals;
	}

	/**
	 * Define a template for each (extra-cellular) <code>Chemical</code> in the simulation that has
	 * non-standard values for diffusion and degradation constant.
	 */
	public void installChemicalSpecies(Chemical chemical){
		chemicals.put(chemical.getChemicalId(), chemical);
		if(chemical.isDiffusable())
			diffusable_chemicals.put(chemical.getChemicalId(), chemical);
	}

	public void addExtracellularConcentration(String chemical_id, double concentration, double[] position){
		AbstractDiffusionNode diffusion_node = PartitionManagerResolver.I().getByCoordinate(position).getDiffusionNode();
		double existing_concentration = diffusion_node.getChemicalConcentration(chemical_id);
		if(diffusion_node.getChemical(chemical_id) == null)
			diffusion_node.getChemicals().put(chemical_id, getChemicalMap().get(chemical_id).getCopy());
		diffusion_node.setChemicalConcentration(chemical_id, existing_concentration + concentration);
	}
	public void setExtracellularConcentration(String chemical_id, double concentration, double[] position){
		PartitionManagerResolver.I().getByCoordinate(position).getDiffusionNode().setConcentration(chemical_id, concentration, position);
	}

	public void setExtracellularQuantity(String chemical_id, double quantity, double[] position){
		PartitionManagerResolver.I().getByCoordinate(position).getDiffusionNode().setChemicalQuantity(chemical_id, quantity, position);
	}
	public void setExtracellularConcentrationEverywhere(String chemical_id, double concentration){
		for(AbstractDiffusionNode diffusion_node : DiffusionNodeManager.getInstance().getAllDiffusionLeaves())
			diffusion_node.setChemicalConcentration(chemical_id, concentration);
	}
	public void setExtracellularQuantityEverywhere(String chemical_id, double quantity){
		for(AbstractDiffusionNode diffusion_node : DiffusionNodeManager.getInstance().getAllDiffusionLeaves())
			diffusion_node.setChemicalQuantity(chemical_id, quantity);
	}
	public void setTotalExtracellularQuantity(String chemical_id, double quantity){
		quantity = quantity /  DiffusionNodeManager.getInstance().getAllDiffusionLeaves().size();
		for(AbstractDiffusionNode diffusion_node : DiffusionNodeManager.getInstance().getAllDiffusionLeaves())
			diffusion_node.setChemicalQuantity(chemical_id, quantity);
	}
	/**
	 * Get the concentration of a given substance at a given position
	 *
	 * @param chemical_id	the id of the substance
	 * @param position		the position
	 * @return				the concentration of the substance at that position
	 */
	public double getExtracellularConcentration(String chemical_id, double[] position){
		if(!isInBounds(position))
			return 0;
		AbstractDiffusionNode node = PartitionManagerResolver.I().getByCoordinate(position).getDiffusionNode();
		if(node == null)
			return 0;
		return node.getConcentration(chemical_id, position);
	}

	/**
	 * Get the sheppard concentration of a given substance at a given position
	 *
	 * @param chemical_id	the id of the substance
	 * @param position		the position
	 * @return				the concentration of the substance at that position
	 */
	public double getExtracellularSheppardConcentration(String chemical_id, double[] position){
		return PartitionManagerResolver.I().getByCoordinate(position).getDiffusionNode().getSheppardConcentration(chemical_id, position);
	}

	/**
	 * Returns the total quantity of a given substance, both extracellular and intracellular
	 *
	 * @param chemical_id	The substance to quantify
	 * @return				The amount of the substances in both extracellular and intracellular compartments
	 */
	public double getTotalChemicalQuantity(String chemical_id){
		return getTotalExtracellularChemicalQuantity(chemical_id) + getTotalIntracellularChemicalQuantity(chemical_id);
	}

	/**
	 * Returns the total extracellular quantity of a given substance
	 *
	 * @param chemical_id	The substance to quantify
	 * @return				The amount of the substances in both extracellular compartments
	 */
	public double getTotalExtracellularChemicalQuantity(String chemical_id){
		double total = 0;
		for(AbstractDiffusionNode node : DiffusionNodeManager.getInstance().getAllDiffusionLeaves()) {
			Chemical chemical = node.getChemical(chemical_id);
			total += chemical == null ? 0 : chemical.getQuantity();
		}
		return total;
	}

	/**
	 * Returns the total intracellular quantity of a given substance
	 *
	 * @param chemical_id	The substance to quantify
	 * @return				The amount of the substances in intracellular compartments
	 */
	public double getTotalIntracellularChemicalQuantity(String chemical_id){
		double total = 0;
		for(iAgent cell : getCellList())
			if(cell.getBody().getIntracellularChemicals().containsKey(chemical_id))
				total += cell.getBody().getIntracellularChemicals().get(chemical_id).getQuantity();
		return total;
	}

	public double getAverageIntracellularQuantity(String chemical_id){
		double total = 0;
		double n = 0;
		for(iAgent cell : getCellList())
			if(cell.getBody().getIntracellularChemicals().containsKey(chemical_id)){
				total += cell.getBody().getIntracellularChemicals().get(chemical_id).getQuantity();
				n++;
			}
		return total / n;
	}

	public double getAverageIntracellularConcetration(String chemical_id){
		double total = 0;
		double n = 0;
		for(iAgent cell : getCellList())
			if(cell.getBody().getIntracellularChemicals().containsKey(chemical_id)){
				total += cell.getBody().getIntracellularChemicals().get(chemical_id).getConcentration(cell.getBody());
				n++;
			}
		return total / n;
	}

	public Chemical getChemicalAtPosition(String chemical_id, double[] position){
		AbstractPartitionManager p = PartitionManagerResolver.I().getByCoordinate(position);
		return p.getDiffusionNode().getChemical(chemical_id, position);
	}


	public void nodeListLock(){
		node_list_lock.lock();
	}

	public void nodeListUnlock(){
		node_list_lock.unlock();
	}


	/**
	 * @return a random number between, from uniform probability 0 and 1;
	 */
	public static double getRandomDouble(){
		return random.nextDouble();
	}

	/**
	 * returns a random number from gaussian distribution
	 *
	 * @param mean
	 * @param standardDeviation
	 * @return
	 */
	public static double getGaussianDouble(double mean, double standardDeviation){
		return mean + standardDeviation * random.nextGaussian();
	}

	/**
	 * Initialises the random number generator.
	 *
	 * @param seed
	 */
	public static void setRandomSeedTo(long seed){
		random = new Random(seed);
		Matrix.setRandomSeedTo(seed);
	}


	// **************************************************************************
	// Counters
	// **************************************************************************

	public AtomicInteger getAgentCounter(){
		return cell_id_counter;
	}

	public AtomicInteger getPhysicalBondCounter(){
		return physical_bond_counter;
	}

	public AtomicLong getDiffusionNodeCounter(){
		return diffusion_node_counter;
	}

	public AtomicLong getCommandCounter(){
		return command_counter;
	}


	////////////////////////////////////////////////////////////////////////
	////////////////	    Serialization         		////////////////////
	////////////////////////////////////////////////////////////////////////

	@Override
	public void deserialize(DataInputStream is) throws IOException {

		// read world time
		SimulationState.getLocal().simulation_time = is.readDouble();
		SimulationState.getLocal().stage_counter = is.readDouble();

		// read in number of dimensions
		int dimensions = is.readInt();

		double[] min = new double[dimensions];
		double[] max = new double[dimensions];

		// read in world min
		for(int i = 0; i < dimensions; i++)
			min[i] = is.readDouble();

		// read in world max
		for(int i = 0; i < dimensions; i++)
			max[i] = is.readDouble();

		installWorldSize(min[0], max[0], min[1], max[1], min[2], max[2]);

		// deserialize substances
		int num_of_substances = is.readInt();
		for(int i = 0; i < num_of_substances; i++){
			Chemical chemical = new Chemical();
			chemical.deserialize(is);
			installChemicalSpecies(chemical);
		}

		// deserialize interactions
		int num_of_interactions = is.readInt();
		for(int i = 0; i < num_of_interactions; i++){
			SpecificInteraction interaction = new SpecificInteraction();
			interaction.deserialize(is);
			installInteraction(interaction);
		}

		// deserialize the systems
		boolean has_physical_system = is.readBoolean();
		if(has_physical_system){
			String id = is.readUTF();
			physics_solver = Library.getPhysicalSystem(id);
			physics_solver.deserialize(is);
		}
		boolean has_collision_system = is.readBoolean();
		if(has_collision_system){
			String id = is.readUTF();
			collision_solver = Library.getCollisionSystem(id);
			collision_solver.deserialize(is);
		}
		boolean has_diffusion_system = is.readBoolean();
		if(has_diffusion_system){
			String id = is.readUTF();
			diffusion_solver = Library.getDiffusionSystem(id);
			diffusion_solver.deserialize(is);
		}

		PartitionManagerResolver.I().createInitialPartitionManager(
			new double[]{getMinBounds()[0], getMinBounds()[1], getMinBounds()[2]},
			new double[]{getMaxBounds()[0], getMaxBounds()[1], getMaxBounds()[2]}
		);

		// serialize nodes
		bonds_to_install = new ArrayList<>();
		Geometry.id_counter = is.readLong();
		PartitionManager.id_generator = new AtomicLong(is.readLong());

		/*int surface_nodes_size = is.readInt();
		for(int i = 0; i < surface_nodes_size; i++){
			// read the node object reference
			ObjectReference obj_ref = new ObjectReference();
			obj_ref.deserialize(is);
			ORR.getInstance().put(obj_ref);

			// create the physical node
			Sphere sphere = (Sphere)Library.getGeometry("sphere").getCopy();
			SpaceNodeFacade son = new SpaceNodeFacade(obj_ref);
			son.deserialize(is);
			sphere.setSoNode(son);

			AbstractPartitionManager pm = PartitionManagerResolver.getInstance().resolve(obj_ref);
			pm.insert(obj_ref, obj_ref, sphere);

			sphere.setDiameter(0.05);
		}*/

        int nodes_size = is.readInt();
        for(int i = 0; i < nodes_size; i++)
            deserializeNode(is);

		// install all physical bonds
		for(BondInstaller bond_installer : bonds_to_install)
			bond_installer.install();

		// deserialize devices
		int num_of_devices = is.readInt();
		for(int i = 0; i < num_of_devices; i++){
			String device_id = is.readUTF();
			Device device = Library.getDevice(device_id).getCopy();
			device.deserialize(is);
		}

		// deserialize exporters
		int num_of_exporters = is.readInt();
		for(int i = 0; i < num_of_exporters; i++){
			String exporter_type = is.readUTF();
			iExporter exporter = Library.getExporter(exporter_type).getCopy();
			exporter.deserialize(is);
		}

		// deserialize auxiliary
		int num_of_auxiliaries = is.readInt();
		for(int i = 0; i < num_of_auxiliaries; i++){
			iSchedule auxiliary = Library.getSchedule(is.readUTF()).getCopy();
			auxiliary.deserialize(is);
		}
	}

	public transient ArrayList<BondInstaller> bonds_to_install;

	/** Deserialize an individual node **/
    public void deserializeNode(DataInputStream is) throws IOException {

		// read the node object reference
		ObjectReference obj_ref = new ObjectReference();
		obj_ref.deserialize(is);
		ORR.I().put(obj_ref);

		// read the node type
		String type = is.readUTF();

		// create the physical node
		PhysicalNode node = Library.getGeometry(type).getCopy();
		SpaceNodeFacade son = new SpaceNodeFacade(obj_ref);
		son.deserialize(is);
		node.setSoNode(son);

		AbstractPartitionManager pm = PartitionManagerResolver.I().resolve(obj_ref);
		pm.insert(obj_ref, obj_ref, node);

		if(type.equals("sphere"))
			((Geometry)node).setDiameter(2 * obj_ref.getRadius());

		// deserialize the node
		node.deserialize(is);
    }

	public static void serializeNode(PhysicalNode node, DataOutputStream os) throws IOException {
		ObjectReference obj_ref = node.getSoNode().getObjectRef();
		obj_ref.serialize(os);
		os.writeUTF(node.getType());
		node.getSoNode().serialize(os);
		node.serialize(os);
	}

	@Override
	public void serialize(DataOutputStream os) throws IOException {

		double[] min = getMinBounds();
		double[] max = getMaxBounds();

		// write world time
		os.writeDouble(SimulationState.getLocal().simulation_time);
		os.writeDouble(SimulationState.getLocal().stage_counter);

		// write number of dimensions
		os.writeInt(min.length);

		// write min bounds
		for(int i = 0; i < min.length; i++)
			os.writeDouble(min[i]);

		// write max bounds
		for(int i = 0; i < max.length; i++)
			os.writeDouble(max[i]);

		// serialize substances
		os.writeInt(chemicals.size());
		for(Chemical chemical : chemicals.values())
			chemical.serialize(os);

		// serialize interactions
		os.writeInt(interactions.size());
		for(iInteraction interaction : interactions.values())
			interaction.serialize(os);

		// serialize the systems
		boolean has_physical_system = physics_solver != null;
		os.writeBoolean(has_physical_system);
		if(has_physical_system){
			os.writeUTF(physics_solver.getID());
			physics_solver.serialize(os);
		}

		boolean has_collision_system = collision_solver != null;
		os.writeBoolean(has_collision_system);
		if(has_collision_system){
			os.writeUTF(collision_solver.getID());
			collision_solver.serialize(os);
		}

		boolean has_diffusion_system = diffusion_solver != null;
		os.writeBoolean(has_diffusion_system);
		if(has_diffusion_system){
			os.writeUTF(diffusion_solver.getID());
			diffusion_solver.serialize(os);
		}

		// get all of the nodes
		ArrayList<PhysicalNode> nodes = getPhysicalNodes().getNodes();
		os.writeLong(Geometry.id_counter);
		os.writeLong(PartitionManager.id_generator.get());

		/*os.writeInt(surface_nodes.size());
		synchronized(surface_nodes){
			for(PhysicalNode node : surface_nodes){
				ObjectReference obj_ref = node.getSoNode().getObjectRef();
				obj_ref.serialize(os);
				node.getSoNode().serialize(os);
			}
		}*/

		// serialize each node
        os.writeInt(nodes.size());
		synchronized(nodes){
			for(PhysicalNode node : nodes)
				serializeNode(node, os);
		}

		// serialize devices
		os.writeInt(devices.size());
		for(iDevice device : devices.values()){
			os.writeUTF(device.getDeviceId());
			device.serialize(os);
		}

		// serialize exporters
		os.writeInt(exporters.size());
		for(iExporter exporter: exporters.values()){
			os.writeUTF(exporter.getExporterType());
			exporter.serialize(os);
		}

		// serialize devices
		os.writeInt(schdules.size());
		for(iSchedule auxiliary: schdules.values()){
			os.writeUTF(auxiliary.getScheduleID());
			auxiliary.serialize(os);
		}
	}

	public Geometry getGeometry(long geometry_id){
		return geometry_map.get(geometry_id);
	}

	public double getWorldVolumeInLitres(){
		return getWorldVolumeAsCubicLength() / Math.pow(Units.convertLength("m"), 3) * 1000;
	}

	public double getWorldVolumeAsCubicLength(){
		double[] max_bounds = getMaxBounds();
		double volume = max_bounds[0] * 2;
		for(int i = 1; i < max_bounds.length; i++)
			volume *= max_bounds[i] * 2;
		return volume;
	}

	public SpaceNodeFacade getInitialNode(){
		return initial_node;
	}
	public HashMap<double[], String> getCellsInitial(){
		return cells_initial;
	}


}
