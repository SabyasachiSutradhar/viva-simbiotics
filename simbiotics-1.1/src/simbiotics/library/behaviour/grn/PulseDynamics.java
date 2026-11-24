package simbiotics.library.behaviour.grn;

import simbiotics.plugs.base.Behaviour;
import simbiotics.core.engine.Constants;

/**
 * Created by jonny on 18/01/16.
 */
public class PulseDynamics extends Behaviour {

    /** Constructors and copy **/
    public PulseDynamics(){}
    public PulseDynamics getCopy(){
        return new PulseDynamics();
    }

    /** Run and apply **/
    public void run(){
        double rate = 0.1;
        double value = (double) agent.getState("rnaLuxI_RNAP").getValue();
        value += (rate * Constants.get("TIME_STEP"));
        agent.getState("rnaLuxI_RNAP").setValue(value);
    }

    @Override
    public void apply(){
    }
}
