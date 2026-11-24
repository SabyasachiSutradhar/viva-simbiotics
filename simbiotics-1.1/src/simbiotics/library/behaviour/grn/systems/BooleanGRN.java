package simbiotics.library.behaviour.grn.systems;

import simbiotics.plugs.base.Behaviour;
import simbiotics.plugs.base.State;
import simbiotics.plugs.base.States;
import simbiotics.plugs.interfaces.iAgent;
import simbiotics.plugs.interfaces.iState;
import simbiotics.core.model.World;
import simbiotics.utils.logic.operators.BooleanOperator;
import simbiotics.utils.logic.network.BooleanNetwork;
import simbiotics.utils.logic.network.BooleanNetworkNode;
import simbiotics.utils.logic.network.BooleanRule;
import simbiotics.utils.resolvers.MechanismResolver;
import simbiotics.plugs.interfaces.iHaveMechanism;

import java.util.ArrayList;

/**
 * Created by jonny on 18/01/16.
 */
public class BooleanGRN extends Behaviour implements iHaveMechanism {

    public double update_period = 0;
    public BooleanNetwork network = new BooleanNetwork();

    private double current_time;
    private double last_update;

    /** Constructors and copy **/
    public BooleanGRN(){
        super("boolean_grn");
        MechanismResolver.add(this);
    }
    public BooleanGRN(double update_period){
        this(update_period, new BooleanNetwork());
    }
    public BooleanGRN(double update_period, States states){
        this();
        this.update_period = update_period;
        this.last_update = 0;
        this.network = new BooleanNetwork();
        for(iState state : states.getStates())
            addState(state.getStateId());
    }
    public BooleanGRN(double update_period, BooleanNetwork network){
        this();
        this.update_period = update_period;
        this.last_update = 0;
        this.network = network;
    }
    public BooleanGRN getCopy(){
        BooleanGRN grn = new BooleanGRN(update_period, network.getCopy());
        grn.behaviour_id = behaviour_id;
        grn.behaviour_type = behaviour_type;
        grn.inheritance_probability = inheritance_probability;
        return grn;
    }

    public void resolveMechanism(){
        network.generateNodePropositions();
    }

    public void setAgent(iAgent agent){
        super.setAgent(agent);

        for(BooleanRule edge : network.edges){
            if(network.getNode(edge.state_a) == null)
                network.addNode(new BooleanNetworkNode(edge.state_a));
            if(network.getNode(edge.state_b) == null)
                network.addNode(new BooleanNetworkNode(edge.state_b));
        }
        for(BooleanNetworkNode node : network.getNodes())
            if(this.agent.getState(node.getId()) == null)
                this.agent.getStates().add(new State(node.getId()));
    }

    /** Run and apply **/
    public void run(){
        if((current_time = World.getInstance().getWorldTime()) < last_update + update_period)
            return;
        last_update = current_time;
        network.run();
    }
    public void apply(){
        writeStatesToCell();
    }

    /** Add a node to the network **/
    public void addState(String node_id){
        addState(node_id, true);
    }

    /** Add a new gene to the network with a given boolean state **/
    public void addState(String node_id, boolean state){
        BooleanNetworkNode node = new BooleanNetworkNode(node_id, state);
        network.addNode(node);
    }

    public void setStates(ArrayList<iState> states){
        for(iState gene : states)
            network.addNode(new BooleanNetworkNode(gene.getStateId(), gene.isActive()));
    }

    /** Add a relation between two genes in the network **/
    public void addEffector(String node_a, String effect, String node_b){
        network.addEdge(node_a, effect, node_b);
    }

    /** Add a relation between two genes in the network **/
    public void addEffector(String node_a, String effect, String node_b, BooleanOperator operator){
        network.addEdge(node_a, effect, node_b, operator);
    }


    public void loadStatesFromCell(){
        setStates(agent.getStates().getStates("gene"));
    }
    public void writeStatesToCell(){
        for(BooleanNetworkNode node : network.getNodes())
            agent.getState(node.getId()).setActive(node.getState());
    }

    public BooleanNetwork getNetwork(){ return network; }
}
