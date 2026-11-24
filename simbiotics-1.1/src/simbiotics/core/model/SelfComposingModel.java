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

import cx3dp.spacialOrganisation.PartitionManagerResolver;
import simbiotics.core.objects.BindingSite;
import simbiotics.library.chemistry.Chemical;
import simbiotics.plugs.base.CellSpecies;
import simbiotics.utils.json.JSONPipe;
import simbiotics.plugs.interfaces.iSurfaceProperty;
import simbiotics.core.objects.PhysicalForce;
import simbiotics.plugs.base.*;
import simbiotics.plugs.interfaces.*;
import simbiotics.visualisation.graphics.drawers.Drawer;
import simbiotics.library.links.triggers.base.Action;
import simbiotics.library.links.triggers.base.Condition;
import simbiotics.library.physics.systems.diffusion.StandardDiffusion;
import simbiotics.library.physics.systems.physics.StandardPhysics;
import simbiotics.utils.tools.UnitsOld;
import simbiotics.library.structures.NetworkData;
import simbiotics.core.engine.SimbioticsConfig;
import simbiotics.core.engine.Library;
import simbiotics.core.boundaries.BoundaryCondition;
import simbiotics.library.behaviour.network.CellNetwork;
import simbiotics.library.geometry.Sphere;
import simbiotics.core.solvers.DiffusionSolver;
import simbiotics.library.loader.parsers.JSONModelParser;
import simbiotics.utils.logic.network.BooleanNetworkNode;
import simbiotics.core.engine.Constants;

import java.awt.*;
import java.util.Map;

/**
 * Created by jonny on 14/07/15.
 */
public class SelfComposingModel extends Model {

    /** Build the model **/
    public void build(){

        /* Parse the model */
        JSONModelParser.parseModel(SimbioticsConfig.model_file);

        /* Define constants_map */
        for(Map.Entry<String,Double> constant: ModelData.constants.entrySet())
            Constants.defineConstant(constant.getKey(), constant.getValue());

        /* Define boundaries */
        for(Map.Entry<String, BoundaryCondition> boundary_entry : ModelData.boundary_map.entrySet()){
            BoundaryCondition boundary = boundary_entry.getValue().getCopy();
            if(boundary != null)
                defineBoundary(boundary.axis, boundary.axis_face, boundary);
        }

        /* Define world */
        defineWorldSize(UnitsOld.micronsToPixels(ModelData.getWorld()[0]), UnitsOld.micronsToPixels(ModelData.getWorld()[1]), UnitsOld.micronsToPixels(ModelData.getWorld()[2]));

        PartitionManagerResolver.I().checkNSplit(SimbioticsConfig.partition_depth);

        /* Define physics */
        definePhysics(Library.getPhysicalSystem(ModelData.systems_map.get("physics")));
        defineCollisions(Library.getCollisionSystem(ModelData.systems_map.get("collisions")));

        DiffusionSolver diffusion_system = Library.getDiffusionSystem(ModelData.systems_map.get("diffusion"));
        if(diffusion_system == null)
            diffusion_system = new StandardDiffusion();


        diffusion_system.setNodeDepth(SimbioticsConfig.node_depth);
        defineDiffusion(diffusion_system);

        // if physics not defined, create the standard physics object
        if(getPhysics() == null)
            definePhysics(new StandardPhysics());

        for(Map.Entry<String, PhysicalForce> force_entry: ModelData.forces_map.entrySet())
            getPhysics().defineForce(force_entry.getValue());

        /* Define morphologies */
        for(Map.Entry<String, iMorphology> morphology_entry: ModelData.morphology_map.entrySet())
            defineMorphology(morphology_entry.getValue(), morphology_entry.getKey());

        /* Define initial conditions */
        for(Map.Entry<String, iInitialCondition> initial_condition : ModelData.initial_conditions.entrySet())
            defineInitialCondition(initial_condition.getValue(), initial_condition.getKey());

        /* Define cell colours */
        for(Map.Entry<String,Color> cell_colour: ModelData.species_colours.entrySet())
            World.getInstance().defineCellColour(cell_colour.getKey(), cell_colour.getValue());

        /* Define substances */
        for(Map.Entry<String, Chemical> chmeical: ModelData.chemicals.entrySet())
            defineChemicalSpecies(chmeical.getValue());

        /* Define binding sites */
        for(String binding_site_id: ModelData.binding_sites)
            defineBindingSite(new BindingSite(binding_site_id));

         /* Define states */
        for(Map.Entry<String, iState> state: ModelData.state_map.entrySet())
            defineState(state.getValue(), state.getKey());

         /* Define links */
        for(Map.Entry<String, iLink> link: ModelData.link_map.entrySet())
            defineLink(link.getValue(), link.getKey());

         /* Define surface properties */
        for(Map.Entry<String, iSurfaceProperty> mechanism: ModelData.surface_properties.entrySet())
            defineSurfaceProperty(mechanism.getValue(), mechanism.getKey());

        /* Define interaction mechanisms */
        for(Map.Entry<String, iInteractionMechanism> mechanism: ModelData.interaction_mechanisms.entrySet())
            defineInteractionMechanism(mechanism.getValue());

        /* Define interactions */
        for(Map.Entry<String, iInteraction> interaction: ModelData.interactions.entrySet())
            defineInteraction(interaction.getValue());

        /* Define conditions */
        for(Map.Entry<String, Condition> condition: ModelData.conditions.entrySet())
            defineCondition(condition.getValue(), condition.getKey());

        /* Define actions */
        for(Map.Entry<String, Action> action: ModelData.actions.entrySet())
            defineAction(action.getValue(), action.getKey());

        /* Define networks */
        for(Map.Entry<String, NetworkData> network: ModelData.networks.entrySet()){
            defineCellBehaviour(
                    new CellNetwork<BooleanNetworkNode>(
                            ModelData.states.get(network.getValue().getNetworkStatesId()).getCopy(),
                            ModelData.transitions.size() == 0 ? null : ModelData.transitions.get(network.getValue().getNetworkTransitionsId()).getCopy(),
                            BooleanNetworkNode.class
                    ),
                    ModelData.modules_id_map.get(network.getKey()),
                    network.getKey()
            );
        }

        /* Define species list */
        for(String species_id: ModelData.species_list){

            // resolve states
            String[] state_list = ModelData.species_states.get(species_id);
            States states = new States();
            if(state_list != null){
                for(String state_id : state_list){
                    String[] tokens = state_id.split("\\(");
                    if(tokens.length > 1)
                        state_id = tokens[1].replace(")", "").replace(" ", "").replace("id: ", "");
                    iState state = World.getInstance().getStates().get(state_id);
                    if(state == null)
                        World.getInstance().installState(state = new State(state_id), state_id);
                    states.add(state.getCopy());
                }
            }

            // resolve links
            String[] link_list = ModelData.species_links.get(species_id);
            Links links = new Links();
            if(link_list != null){
                for(String link_id : link_list){
                    links.add(World.getInstance().getLinks().get(link_id).getCopy());
                }
            }

            defineCellSpecies(
                    new CellSpecies(
                            species_id,
                            resolveCellColour(species_id),
                            states,
                            links,
                            ModelData.species_morphologies.get(species_id)
                    )
            );
        }

        /* Define modules */
        for(String module_id: ModelData.modules_map.keySet()){
            iBehaviour behaviour = generateModule(module_id);
            defineCellBehaviour(
                    behaviour,
                    ModelData.modules_id_map.get(module_id),
                    module_id
            );

            if(ModelData.species_modules_data.containsKey(module_id)){
                try{
                    JSONPipe.loadJSONData(ModelData.species_modules_data.get(module_id), behaviour);
                }catch(Exception e){
                    e.printStackTrace();
                }
            }
        }

        /* Add modules to species_list */
        for(Map.Entry<String, String[]> species_module_set: ModelData.species_modules.entrySet()){
            for(int i = 0; i < species_module_set.getValue().length; i++){
                String module_id = species_module_set.getValue()[i];
                String module_type = ModelData.modules_id_map.get(module_id);
                iBehaviour module_template = getBehaviour(module_id);

                if(module_template == null){
                    System.err.println("SelfComposingModel : Error! Could not load module ["+module_id+"] as it does not exist in the library");
                    continue;
                }
                iBehaviour module = module_template.getCopy();
                module.setBehaviourId(module_id);
                module.setBehaviourType(module_type);

                getCellTemplate(species_module_set.getKey()).addModule(module);
            }
        }

        /* Define populations */
        for(Map.Entry<String,Integer> population: ModelData.species_populations.entrySet())
            definePopulation(population.getKey(), population.getValue());

        /* Define devices */
        for(Map.Entry<String, Device> device: ModelData.devices_map.entrySet())
            defineDevice(device.getValue(), device.getKey());

        /* Define exporters */
        for(Map.Entry<String, Exporter> exporter: ModelData.exporters_map.entrySet()){
            Exporter new_exporter = exporter.getValue();
            if(new_exporter == null){
                System.err.println("SelfComposingModel : Error! Could not load the exporter [" + exporter.getKey() + "]");
                continue;
            }
            new_exporter.setModel(this);
            defineExporter(new_exporter, exporter.getKey());
        }

        /* Define schedules */
        for(Map.Entry<String, iSchedule> schedule_entry: ModelData.schedule_map.entrySet()){
            iSchedule schedule = schedule_entry.getValue();
            defineSchedule(schedule, schedule_entry.getKey());
            schedule.init(this);
        }

        /* Define drawers */
        if(SimbioticsConfig.gui)
            for(Map.Entry<String, Drawer> drawer: ModelData.drawers.entrySet())
                defineDrawer(drawer.getValue(), drawer.getKey());
    }

    /** Step (called at each iteration) **/
    public void poststep(){

    }

    /** Generate a module given a module key **/
    public iBehaviour generateModule(String module_key){
        return ModelData.modules_map.get(module_key);
    }

    /** Generate a geometry based on a species id **/
    public Geometry generateGeometry(String species_id){
        Geometry geometry = Library.getGeometry(ModelData.species_shapes.get(species_id));
        if(geometry == null)
            return new Sphere();
        Geometry geometry_copy = geometry.getCopy();
        geometry_copy.setBirthDiameter(UnitsOld.micronsToPixels(ModelData.species_radius.get(species_id)));
        return geometry_copy;
    }

    /** Resolve the cell colour - use defined colour, if not present, generate a random colour **/
    public Color resolveCellColour(String species_id){
        return ModelData.species_colours.containsKey(species_id) ? ModelData.species_colours.get(species_id) : generateRandomColour();
    }

    /** Generate a random colour **/
    public Color generateRandomColour() {
        return new Color((int)(Math.random()*255), (int)(Math.random()*255), (int)(Math.random()*255), 150);
    }


}
