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

package simbiotics.plugs.base;

import simbiotics.library.agents.Cell;
import simbiotics.plugs.interfaces.*;
import simbiotics.library.morphologies.SphericalBody;
import simbiotics.core.model.World;
import simbiotics.utils.annotations.DomainBinding;
import simbiotics.core.engine.Constants;

import java.awt.*;
import java.util.ArrayList;
import java.util.Collection;

/**
 * Created by jonny on 10/07/15.
 */
public class CellSpecies implements iCellSpecies {
    public String id;

    @DomainBinding(target="morphologies")
    public String morphology_id;
    public Color color;
    public Geometry geometry;
    public iMorphology morphology;
    public ArrayList<iBehaviour> behaviours;
    public States states;
    public Links links;

    public CellSpecies(String id, Color color, String morphology_id, String... module_ids){
        this.id = id;
        this.color = color;
        this.morphology_id = morphology_id;
        this.behaviours = new ArrayList<>();
        for(String module_id : module_ids) behaviours.add(World.getInstance().getCellBehaviour(module_id));
    }
    public CellSpecies(String id, Color color, States states, String morphology_id, String... module_ids){
        this.id = id;
        this.color = color;
        this.states = states;
        this.morphology_id = morphology_id;
        this.behaviours = new ArrayList<>();
        for(String module_id : module_ids) behaviours.add(World.getInstance().getCellBehaviour(module_id));
    }

    public CellSpecies(String id, Color color, Links links, String morphology_id, String... module_ids){
        this.id = id;
        this.color = color;
        this.links = links;
        this.morphology_id = morphology_id;
        this.behaviours = new ArrayList<>();
        for(String module_id : module_ids) behaviours.add(World.getInstance().getCellBehaviour(module_id));
    }
    public CellSpecies(String id, Color color, States states, Links links, String morphology_id, String... module_ids){
        this.id = id;
        this.color = color;
        this.states = states;
        this.links = links;
        this.morphology_id = morphology_id;
        this.behaviours = new ArrayList<>();
        for(String module_id : module_ids) behaviours.add(World.getInstance().getCellBehaviour(module_id));
    }

    /** Constructors **/
    public CellSpecies(String id, Color color, Geometry geometry){
        this.id = id;
        this.color = color;
        this.geometry = geometry;
        this.behaviours = new ArrayList<>();
    }
    public CellSpecies(String id, Color color, iMorphology morphology){
        this.id = id;
        this.color = color;
        this.morphology = morphology;
        this.behaviours = new ArrayList<>();
    }
    public CellSpecies(String id, Color color, States states, Geometry geometry){
        this.id = id;
        this.color = color;
        this.geometry = geometry;
        this.states = states;
        this.behaviours = new ArrayList<>();
    }
    public CellSpecies(String id, Color color, States states, Links links, String morphology_id){
        this.id = id;
        this.color = color;
        this.morphology_id = morphology_id;
        this.states = states;
        this.links = links;
        this.behaviours = new ArrayList<>();
    }
    public CellSpecies(String id, Color color, States states, Links links, Geometry geometry){
        this.id = id;
        this.color = color;
        this.geometry = geometry;
        this.states = states;
        this.links = links;
        this.behaviours = new ArrayList<>();
    }
    public CellSpecies(String id, Color color, Geometry geometry, String... module_ids){
        this.id = id;
        this.color = color;
        this.geometry = geometry;
        this.behaviours = new ArrayList<>();
        for(String module_id : module_ids) behaviours.add(World.getInstance().getCellBehaviour(module_id));
    }
    public CellSpecies(String id, Color color, iMorphology morphology, String... module_ids){
        this.id = id;
        this.color = color;
        this.morphology = morphology;
        this.behaviours = new ArrayList<>();
        for(String module_id : module_ids) behaviours.add(World.getInstance().getCellBehaviour(module_id));
    }
    public CellSpecies(String id, Color color, States states, Geometry geometry, String... module_ids){
        this.id = id;
        this.color = color;
        this.geometry = geometry;
        this.behaviours = new ArrayList<>();
        this.states = states;
        for(String module_id: module_ids) behaviours.add(World.getInstance().getCellBehaviour(module_id));
    }
    public CellSpecies(String id, Color color, States states, Links links, Geometry geometry, String... module_ids){
        this.id = id;
        this.color = color;
        this.geometry = geometry;
        this.behaviours = new ArrayList<>();
        this.states = states;
        this.links = links;
        for(String module_id: module_ids) behaviours.add(World.getInstance().getCellBehaviour(module_id));
    }
    public CellSpecies(String id, Color color, Geometry geometry, iBehaviour... behaviours){
        this.id = id;
        this.color = color;
        this.geometry = geometry;
        this.behaviours = new ArrayList<>();
        for(iBehaviour module: behaviours) this.behaviours.add(module);
    }

    /** Generate a new cell from the template **/
    public iAgent generateCell(double[] position){
        Cell cell = null;
        // create the new cell and set its type
        if(morphology == null && states == null && links == null && behaviours == null){
            //cell = new SimpleCell();
        }else{

        }
        cell = new Cell();
        cell.setCellType(id);

        // try to install the GEOMETRY
        if(geometry != null){
            iBody body = new SphericalBody("singular");
            cell.installBody(body);
            body.addParentGeometry(geometry.getCopy(), position);
            double diameter_variation = geometry.getBirthDiameter() * Constants.get("INITIAL_VOLUME_VARIATION");
            double diameter =  geometry.getBirthDiameter() - (diameter_variation / 2) + (Math.random() * diameter_variation);
            cell.getBody().setDiameter(diameter, true);
        }

        if(morphology == null)
            morphology =  World.getInstance().getMorphologies().get(morphology_id).getCopy();

        // if there is a more complex cell body, load it
        if(morphology != null)
            morphology.install(cell, position);

        // try to install the STATES
        if(states != null)
            cell.installStates(states.getCopy());

        // try to install the MODULES
        if(behaviours != null)
            for(iBehaviour behaviour : getBehaviours())
                cell.installCellBehaviour(behaviour.getBehaviourId(), behaviour.getCopy());


        // try to install the LINKS
        if(links != null)
            cell.installLinks(links.getCopy());

        // set the colour of the cel (sets its geometry colour)
        cell.setColor(color);

        // return newly created cell
        return cell;
    }

    /** Compose cell behaviour **/
    public void addModule(iBehaviour module){
        behaviours.add(module);
    }

    /** Util **/
    public boolean hasStates(){
        return states != null;
    }
    public boolean hasLinks(){
        return links != null;
    }
    public boolean hasModules(){
        return behaviours.size() > 0;
    }

    /** Getters and setters **/
    public String getId(){
        return id;
    }
    public void setId(String id){
        this.id = id;
    }
    public Color getColor(){
        return color;
    }
    public void setColor(Color color){
        this.color = color;
    }
    public Geometry getGeometry(){
        return geometry;
    }
    public void setGeometry(Geometry geometry){
        this.geometry = geometry;
    }
    public ArrayList<iBehaviour> getBehaviours(){
        return behaviours;
    }
    public void setBehaviours(ArrayList<iBehaviour> behaviours){
        this.behaviours = behaviours;
    }
    public Collection<iState> getStates(){
        if(states == null)
            return new ArrayList<>();
        return states.getStates(); }
    public Collection<iLink> getLinks(){
        if(links == null)
            return new ArrayList<>();
        return links.getLinks();
    }
    public void setCellBody(iMorphology cell_body){
        this.morphology = cell_body;
    }
    public iMorphology getMorphology(){
        return morphology;
    }
    public String getType(){
        return "individual_species";
    }
}
