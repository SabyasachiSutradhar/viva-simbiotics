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

package simbiotics.utils.logic.propositional;

import simbiotics.utils.logic.network.BooleanNetworkNode;
import simbiotics.utils.logic.operators.BooleanOperator;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.ArrayList;

/**
 * Created by jonny on 18/01/16.
 */
public class Proposition implements iProposition {

    // expression elements
    private iProposition element_a;
    private iProposition element_b;

    // expression operator
    private BooleanOperator operator;

    // negation variables0
    private boolean negate_a;
    private boolean negate_b;
    private boolean negate_expression;

    // evaluation variables
    private boolean intermediate_a;
    private boolean intermediate_b;
    private boolean result;

    /** Constructors nad copy **/
    public Proposition(){}
    public Proposition(iProposition element_a){
        this.element_a = element_a;
        this.element_b = null;
    }
    public Proposition(iProposition element_a, boolean negate_a){
        this(element_a);
        this.negate_a = negate_a;
    }
    public Proposition(iProposition element_a, BooleanOperator operator, iProposition element_b){
        this.element_a = element_a;
        this.element_b = element_b;
        this.operator = operator;
        this.negate_expression = false;
        this.negate_a = false;
        this.negate_b = false;
    }
    public Proposition(iProposition element_a, BooleanOperator operator, iProposition element_b, boolean negate_a, boolean negate_b, boolean negate_expression){
        this.element_a = element_a;
        this.element_b = element_b;
        this.operator = operator;
        this.negate_a = negate_a;
        this.negate_b = negate_b;
        this.negate_expression = negate_expression;
    }
    public Proposition(iProposition element_a, iProposition element_b, BooleanOperator operator, boolean negate_expression){
        this(element_a, operator, element_b);
        this.negate_expression = negate_expression;
        this.negate_a = false;
        this.negate_b = false;
    }
    public Proposition getCopy(){
        return new Proposition(element_a, operator, element_b, negate_a, negate_b, negate_expression);
    }

    /** Evaluate the predicate expression (recursively solve sub-predicates and 'bubble up' solution) **/
    public boolean evaluate(){

        // if this the base of a predicate (only has one element) then return its state
        if(!isComposite())
            return result = negate_a ? !element_a.getState() : element_a.getState();

        // negate individual elements
        if(!element_a.isComposite()) intermediate_a = negate_a ? !element_a.getState() : element_a.getState();
        else intermediate_a = negate_a ? !element_a.evaluate() : element_a.evaluate();
        if(!element_b.isComposite()) intermediate_b = negate_b ? !element_b.getState() : element_b.getState();
        else intermediate_b = negate_b ? !element_b.evaluate() : element_b.evaluate();

        // operate over elements
        switch(operator){
            case AND:   result = intermediate_a && intermediate_b;    break;
            case OR:    result = intermediate_a || intermediate_b;    break;
            case XOR:   result = intermediate_a ^  intermediate_b;    break;
        }

        // negate expression
        result = negate_expression ? !result : result;

        // return the calculated result
        return result;
    }

    /** Generate the proposition tree **/
    public ArrayList<iProposition> getPropositionTree(){
        ArrayList<iProposition> proposition_tree = new ArrayList<>();

        // BASE CASE: if this is a leaf, return it to stop recursion
        if(element_a instanceof BooleanNetworkNode && element_b instanceof BooleanNetworkNode){
            proposition_tree.add(this);
            return proposition_tree;
        }

        // RECURSIVE CASE: if element A has a subtree, append to to the tree
        if(element_a instanceof Proposition){
            ArrayList<iProposition> sub_tree_a = element_a.getPropositionTree();
            proposition_tree.addAll(sub_tree_a);
        }

        // RECURSIVE CASE: if element B has a subtree, append to to the tree
        if(element_b instanceof Proposition){
            ArrayList<iProposition> sub_tree_b = element_b.getPropositionTree();
            proposition_tree.addAll(sub_tree_b);
        }

        // add this branch to the proposition tree
        proposition_tree.add(this);
        return proposition_tree;
    }

    public String toString(){
        return "<" + (negate_a ? "!" : "") + element_a + (element_a.isComposite() ? "" :  "("+ element_a.getState()+") ") + (isComposite() ? operator + " " + (negate_b ? "!" : "") + element_b + "("+element_b.getState()+")>" : "");
    }

    public boolean getState(){
        return result;
    }

    public boolean isComposite(){
        return element_b != null;
    }

    public void append(Proposition proposition){
        if(element_a == null){
            this.element_a = proposition.element_a;
            this.element_b = proposition.element_b;
            this.operator = proposition.operator;
            this.negate_a = proposition.negate_a;
            this.negate_b = proposition.negate_b;
            this.negate_expression = proposition.negate_expression;
        } else if (!isComposite()){
            this.element_b = proposition;
        }else{
            this.element_a = getCopy();
            this.element_a = proposition;
        }

        System.out.println("Proposition.append() : " + this);
    }

    public void setComposite(BooleanOperator operator, iProposition related_node){
        this.element_b = related_node;
        this.operator = operator;
    }

    public void setComposite(BooleanOperator operator, iProposition related_node, boolean negate_b){
        setComposite(operator, related_node);
        negateB(negate_b);
    }

    public void setComposite(iProposition original_proposition, BooleanOperator operator, iProposition related_node){
        setElementA(original_proposition);
        setComposite(operator, related_node);
    }

    public void setComposite(iProposition original_proposition, BooleanOperator operator, iProposition related_node, boolean negate_b){
        setComposite(original_proposition, operator, related_node);
        negateB(negate_b);
    }

    public boolean hasChildren(){
        return true;
    }


    public void negateA(boolean negate_a){
        this.negate_a = negate_a;
    }

    public void negateB(boolean negate_b){
        this.negate_b = negate_b;
    }



    public boolean isElementB(iProposition element){
        return element_a.equals(element);
    }
    public iProposition getElementA(){
        return element_a;
    }

    public void setElementA(iProposition element_a){
        this.element_a = element_a;
    }

    public iProposition getElementB(){
        return element_b;
    }
    public void setElementB(iProposition element_b){
        this.element_b = element_b;
    }
    public BooleanOperator getOperator(){
        return operator;
    }
    public void setOperator(BooleanOperator operator){
        this.operator = operator;
    }
    public boolean getNegateA(){
        return negate_a;
    }
    public void setNegateA(boolean negate_a){
        this.negate_a = negate_a;
    }
    public boolean getNegateB(){
        return negate_b;
    }
    public void setNegateB(boolean negate_b){
        this.negate_b = negate_b;
    }
    public boolean getNegateExpression(){
        return negate_expression;
    }
    public void setNegateExpression(boolean negate_expression){
        this.negate_expression = negate_expression;
    }



    ////////////////////////////////////////////////////////////////////////
    ////////////////	    Serialization         		////////////////////
    ////////////////////////////////////////////////////////////////////////

    @Override
    public void deserialize(DataInputStream is) throws IOException{
        negate_a = is.readBoolean();
        negate_b = is.readBoolean();
        negate_expression = is.readBoolean();
        operator = BooleanOperator.valueOf(is.readUTF());
        element_a = new Proposition();
        element_a.deserialize(is);
        element_b = new Proposition();
        element_b.deserialize(is);
    }

    @Override
    public void serialize(DataOutputStream os) throws IOException {
        os.writeBoolean(negate_a);
        os.writeBoolean(negate_b);
        os.writeBoolean(negate_expression);
        os.writeUTF(operator.name());
        element_a.serialize(os);
        element_b.serialize(os);
    }
}
