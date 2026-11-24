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

package simbiotics.utils.logic.network;

import simbiotics.plugs.interfaces.iState;
import simbiotics.utils.annotations.DomainBinding;
import simbiotics.utils.logic.operators.BooleanOperator;
import simbiotics.utils.logic.propositional.Proposition;
import simbiotics.utils.logic.propositional.iProposition;
import simbiotics.plugs.interfaces.iNode;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.ArrayList;

/**
 * Created by jonny on 18/01/16.
 */
public class BooleanNetworkNode implements iProposition, iNode {

    // node id
    @DomainBinding(target="states")
    public String state_id = "";

    // node current state
    public boolean state = true;

    // node new state (calculated for synchronous updating of network)
    protected boolean new_state;

    // the state change rule (transition is in form of propositional logic for a boolean network)
    protected Proposition transition;

    /** Constructor and copy **/
    public BooleanNetworkNode(){}
    public BooleanNetworkNode(String state_id){
        this(state_id, true);
    }
    public BooleanNetworkNode(String state_id, boolean state){
        setId(state_id);
        setState(state);
    }
    public BooleanNetworkNode getCopy() {
        return new BooleanNetworkNode(state_id, state);
    }

    /** Add a new edge to this node **/
    public void addEdge(BooleanNetworkNode related_node, String edge){
       addEdge(related_node, edge, BooleanOperator.AND);
    }

    /** Add a new edge to this node **/
    public void addEdge(BooleanNetworkNode related_node, String edge, BooleanOperator operator){
        if(hasEmptyTransition()){
            transition = new Proposition(related_node, edge.equals("INHIBITS") ? true : false);
            return;
        }

        switch(edge){
            case "ACTIVATES":
                modifyTransition(operator, related_node, false);
                break;
            case "INHIBITS":
                modifyTransition(operator, related_node, true);
                break;
        }
    }

    /** Modify the existing transition (state change rule) for this node **/
    public void modifyTransition(BooleanOperator operator, BooleanNetworkNode related_node, boolean negateB){

        // if the transition is a composite (already has both element_a and element_b filled)
        if(transition.isComposite()){

            // make a copy of that original transition
            iProposition original_proposition = transition.getCopy();

            // append the two new transitions together (add new proposition to the right of the old proposition)
            transition.setComposite(original_proposition, operator, related_node);
        }

        // if the transition only has one element
        else{

            // set the operator and element_b to equal the new proposition
            transition.setComposite(operator, related_node);
        }

        // if this new proposition is describing ihbition (a NOT relation, then negate element b
        if(negateB)
            transition.negateB(negateB);
    }


    /** Evaluate the state change of the node (solve the transition proposition) **/
    public boolean evaluate(){
        if(transition == null)
            return new_state = state;
        return new_state = transition.evaluate();
    }

    /** Update the nodes current state to its calculate new state **/
    public void update(){
        setState(new_state);
    }
    public void loadState(iState state){
        setState(state.isActive());
    }

    public void saveState(iState state){
        state.setActive(getState());
    }

    /** Utility **/
    public boolean hasEmptyTransition(){
        return transition == null;
    }
    public boolean isComposite(){
        return false;
    }

    /** Getters and setters **/
    public Proposition getTransition() {
        return transition;
    }
    public void setTransition(Proposition transition){
        this.transition = transition;
    }
    public void setNewState(boolean new_state){
        this.new_state = new_state;
    }
    public boolean isState(){
        return state;
    }
    public void setState(boolean state){
        this.state = state;
    }
    public boolean getState(){
        return state;
    }
    public String getId(){
        return state_id;
    }
    public void setId(String id){
        this.state_id = id;
    }
    public String toString(){
        return state_id;
    }

    public boolean hasChildren(){
        return false;
    }
    public ArrayList<iProposition> getPropositionTree() {
        return null;
    }



    ////////////////////////////////////////////////////////////////////////
    ////////////////	    Serialization         		////////////////////
    ////////////////////////////////////////////////////////////////////////

    public void deserialize(DataInputStream is) throws IOException{
        new_state = is.readBoolean();
        boolean has_transition = is.readBoolean();
        if(has_transition){
            transition = new Proposition();
            transition.deserialize(is);
        }
    }

    public void serialize(DataOutputStream os) throws IOException {
        os.writeBoolean(new_state);
        os.writeBoolean(!hasEmptyTransition());
        if(!hasEmptyTransition())
            transition.serialize(os);
    }
}
