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

import simbiotics.library.protocol.StandardInitialisationProtocol;
import simbiotics.plugs.interfaces.iProtocol;
import simbiotics.plugs.interfaces.iScheduler;
import simbiotics.core.model.Model;
import simbiotics.utils.orientation.Axis;
import simbiotics.utils.orientation.AxisFace;
import simbiotics.core.model.World;
import cx3dp.simulation.SimulationState;
import cx3dp.spacialOrganisation.AbstractPartitionManager;
import cx3dp.spacialOrganisation.PartitionManagerResolver;
import simbiotics.library.physics.systems.collisions.StandardCollisions;
import simbiotics.library.physics.systems.diffusion.StandardDiffusion;
import simbiotics.library.physics.systems.physics.StandardPhysics;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.Date;


public class Simulator implements Serializable {

	// simulator reference to world and model objects
	public World world;
	public Model model;
	public iScheduler scheduler;
	public ArrayList<iProtocol> initialisation_protocols;

	protected long start_time;

	/** Constructors **/
	public Simulator(){ this(null); }
	public Simulator(Model model){
		defineModel(model);
        world = World.getInstance();
		scheduler = Library.getScheduler(SimbioticsConfig.scheduler).getCopy();
		world.loadDefaultBoundaryConditions();
		installProtocol(new StandardInitialisationProtocol());
	}



	////////////////////////////////////////////////////////////////////////
	////////////////	  Simulation initialisation     ////////////////////
	////////////////////////////////////////////////////////////////////////

	public void buildAndRun(){
		build();
		run();
	}

	/** Initialise the simulator **/
	public void build(){
		provideSolversIfNotDefined();

		if(world.getPhysicsSolver().is2D())
			constrainTo2D();

	    // scheduler parameter_map
		SimulationState.getLocal().saveround = SimbioticsConfig.save_round;
		SimulationState.getLocal().balanceRound = SimbioticsConfig.balance_round;

		// create initial partition if one doesn't already exist
		AbstractPartitionManager partition_manager = generateInitialPartition();

		// generate the diffusion grid
		partition_manager.getDiffusionNode().introduceLayersToDepth(world.hasDiffusionSolver() ? world.getDiffusionSolver().getNodeDepth() : 0);
		partition_manager.introduceLayersToDepth(SimbioticsConfig.partition_depth);
	}

	public void provideSolversIfNotDefined(){
		if(world.getPhysicsSolver() == null)
			model.definePhysics(new StandardPhysics());

		if(world.getDiffusionSolver() == null)
			model.defineDiffusion(new StandardDiffusion(SimbioticsConfig.node_depth));

		if(world.getCollisionSolver() == null)
			model.defineCollisions(new StandardCollisions());
	}

	/** Constrain the simulation behaviour to 2D **/
	public void constrainTo2D(){
		double plane = world.getPhysicsSolver().getPlane();
		Axis axis = world.getPhysicsSolver().getAxis();
		double offset = 0.5;
		double[] world_size = world.getMaxBounds();
		world_size[axis.ordinal()] = 1.0;
		world.installWorldSize(world_size);
		world.updateBoundaryPosition(axis, AxisFace.MAX, plane + offset);
		world.updateBoundaryPosition(axis, AxisFace.MIN, plane - offset);
		world.removeBoundary(axis);
	}




	////////////////////////////////////////////////////////////////////////
	////////////////	 	Running simulation		    ////////////////////
	////////////////////////////////////////////////////////////////////////

	/** Run the simulation **/
	public void run(){

		// initialise the world
		initialiseWorld();

		// time stuff...
		Date currDate;
		long computational_time;
		long beforeTime = new Date().getTime();
		start_time = System.nanoTime();

		// simulation loop
    	while(true){
			model.prestep();
			scheduler.simulateOneStep();
			world.step();
			model.poststep();

			// if simulation unbounded duration, then don't check step
			if(SimbioticsConfig.duration != 0){
				// check if the simulation specified duration has elapsed
				if(World.getInstance().getWorldTime() >= SimbioticsConfig.duration)
					finish();
			}

			currDate = new Date();
			//computational_time = currDate.getTime() - beforeTime;
			beforeTime = currDate.getTime();

		}
    }

	/** Finish the model **/
	public void finish(){
		world.finishExporters();
		Simbiotics.exit();
	}



	////////////////////////////////////////////////////////////////////////
	////////////////	  		Utility    				////////////////////
	////////////////////////////////////////////////////////////////////////

	/** Initialise world **/
	public void initialiseWorld(){
		if(initialisation_protocols != null)
			for(iProtocol initialisation_protocol : initialisation_protocols)
				initialisation_protocol.execute(world, model);
	}

	/** Resolve the initial partition **/
	public AbstractPartitionManager generateInitialPartition(){
		return PartitionManagerResolver.I().getInitialPartitionManager() == null ?
				PartitionManagerResolver.I().createInitialPartitionManager(
					new double[]{world.getMinBounds()[0], world.getMinBounds()[1], world.getMinBounds()[2]},
					new double[]{world.getMaxBounds()[0], world.getMaxBounds()[1], world.getMaxBounds()[2]}
				) :
				PartitionManagerResolver.I().getInitialPartitionManager();
	}


	/** Set the simulator model/world **/
	public void defineModel(Model model){
		this.model = model;
	}
	public Model getModel(){
		return model;
	}
	public void defineWorld(World world){
		this.world = world;
	}
	public World getWorld(){
		return world;
	}
	public long getStartTime(){
		return start_time;
	}


	/** Initialisation protocols **/
	public void installProtocol(iProtocol protocol){
		if(initialisation_protocols == null)
			initialisation_protocols = new ArrayList<>();
		initialisation_protocols.add(protocol);
	}

}
