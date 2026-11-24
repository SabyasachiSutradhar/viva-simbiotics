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

package simbiotics.library.behaviour.network;

import simbiotics.core.engine.Library;
import simbiotics.library.agents.Cell;
import simbiotics.plugs.base.States;
import simbiotics.plugs.interfaces.iLink;
import simbiotics.plugs.interfaces.iState;
import simbiotics.plugs.base.Behaviour;
import simbiotics.core.model.World;
import simbiotics.plugs.base.Links;
import simbiotics.utils.logic.network.Transitions;
import simbiotics.utils.logic.operators.BooleanOperator;
import simbiotics.core.engine.Constants;
import simbiotics.plugs.interfaces.iNetwork;
import simbiotics.plugs.interfaces.iNode;
import simbiotics.utils.logic.network.BooleanNetwork;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;

/**
 * Created by jonny on 18/01/16.
 */
public class CellNetwork<tNode extends iNode> extends Behaviour {

    // the cell network
    protected iNetwork<tNode> network;

    // network update frequency
    protected double current_time;
    protected double time_step;
    protected double last_update;

    // the bindings between the cell states and its behaviours
    private Links links;

    /** Constructors and copy **/
    public CellNetwork(){
        this(0);
    }
    public CellNetwork(double update_period){
        this(update_period, new BooleanNetwork());
    }
    public CellNetwork(States states, Class node_class){
        this(Constants.get("TIME_STEP"), new BooleanNetwork());
        for(iState state : states.getStates())
            tryAddNodeFromState(state, node_class);
    }
    public CellNetwork(States states, Transitions transitions, Class node_class){
        this(Constants.get("TIME_STEP"), new BooleanNetwork());
        for(iState state : states.getStates())
            tryAddNodeFromState(state, node_class);
        if(transitions == null)
            return;
        for(Transitions.Transition transition : transitions.getAll())
            addEdge(transition.getStateA(), transition.getTransition(), transition.getStateB());
    }
    public CellNetwork(double update_period, States states, Class node_class){
        this(update_period, new BooleanNetwork());
        for(iState state : states.getStates())
            tryAddNodeFromState(state, node_class);
    }
    public CellNetwork(double update_period, States states, Transitions transitions, Class node_class){
        this(update_period, new BooleanNetwork());
        for(iState state : states.getStates())
            tryAddNodeFromState(state, node_class);
        for(Transitions.Transition transition : transitions.getAll())
            addEdge(transition.getStateA(), transition.getTransition(), transition.getStateB(), transition.getOperator());
    }
    public CellNetwork(double update_period, iNetwork network){
        this(update_period, network, null);
    }
    public CellNetwork(double update_period, iNetwork network, States states, Class node_class){
        this(update_period, network, null);
        for(iState state : states.getStates())
            tryAddNodeFromState(state, node_class);
    }
    public CellNetwork(double update_period, iNetwork network, Links links){
        setBehaviourType("cell_network");
        this.time_step = update_period;
        this.last_update = 0;
        this.network = network;
        this.links = links;
    }
    public CellNetwork getCopy(){
        Links new_links = null;
        if(links != null)
            new_links = links.getCopy();
        CellNetwork new_network = new CellNetwork(time_step, network.getCopy(), new_links);;
        new_network.behaviour_id = behaviour_id;
        new_network.inheritance_probability = inheritance_probability;
        return new_network;
    }

    /** Run the network **/
    public void run(){
        if((current_time = World.getInstance().getWorldTime()) < last_update + time_step)
            return;

        if(links != null)
            links.apply();

        last_update = current_time;
        readStatesFromCell();
        network.run();
    }

    /** Apply all updates synchronously **/
    public void apply(){
        writeStatesToCell();
    }

    /** Try to generate a node of a given type from a given state **/
    public void tryAddNodeFromState(iState state, Class node_class){
        try{
            addNode((tNode)Class.forName(node_class.getName()).getConstructor(String.class, Boolean.TYPE).newInstance(state.getStateId(), state.isActive()));
        }catch(Exception e){
            System.out.println("CellNetwork.tryAddNodeFromState() : Failed to convert state " + state.getStateId() + " into a node of type " + node_class.getSimpleName());
            e.printStackTrace();
        }
    }
    /** Add a node to the network **/
    public void addNode(tNode node){
        network.addNode(node);
    }
    /** Add a relation between two genes in the network **/
    public void addEdge(String node_a, String effect, String node_b){
        network.addEdge(node_a, effect, node_b);
    }
    /** Add a relation between two genes in the network **/
    public void addEdge(String node_a, String effect, String node_b, BooleanOperator operator){
        network.addEdge(node_a, effect, node_b, operator);
    }

    /** Update the network nodes from the parent cell states **/
    public void readStatesFromCell(){
        for(iState state: agent.getStatesList()){
            iNode node = network.getNode(state.getStateId());
            if(node != null)
                node.loadState(state);
        }
    }

    /** Update the cell states based on the network nodes **/
    public void writeStatesToCell(){
        for(iState state: agent.getStatesList()){
            iNode node = network.getNode(state.getStateId());
            if(node != null)
             node.saveState(state);
        }
    }

    /** Link a state to a behaviour **/
    public void link(String a, iLink link, String b){
        if(links == null)
            links = new Links();
        link.setA(b);
        link.setB(a);
        links.add(link);
    }

    /** Link a state to a behaviour **/
    public void addLink(iLink link){
        if(links == null) links = new Links();
        links.add(link);
    }

    /** Merge this cell network with another cell network - could be used during conjugation/gene transfer **/
    public void merge(CellNetwork<tNode> other_network){
        network.merge(other_network.getNetwork());
    }

    /** Getters and setters **/
    public void setCell(Cell cell){
        super.setAgent(cell);
        if(links != null)
            links.install(cell);
    }
    public void setLinks(Links links) {
        this.links = links;
    }
    public Links getLinks() {
        return links;
    }
    public iNetwork<tNode> getNetwork(){
        return network;
    }
    public String toString(){
        return network.toString();
    }



    ////////////////////////////////////////////////////////////////////////
    ////////////////	    Serialization         		////////////////////
    ////////////////////////////////////////////////////////////////////////

    @Override
    public void deserialize(DataInputStream is) throws IOException{
        super.deserialize(is);
        String network_id = is.readUTF();
        network = Library.getNetwork(network_id);
        network.deserialize(is);
        time_step = is.readDouble();
        last_update = is.readDouble();
        current_time = is.readDouble();
    }

    @Override
    public void serialize(DataOutputStream os) throws IOException {
        super.serialize(os);
        os.writeUTF(network.getNetworkType());
        network.serialize(os);
        os.writeDouble(time_step);
        os.writeDouble(last_update);
        os.writeDouble(current_time);
    }
}
