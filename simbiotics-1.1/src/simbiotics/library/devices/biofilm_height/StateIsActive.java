package simbiotics.library.devices.biofilm_height;

import simbiotics.plugs.interfaces.iState;

/**
 * Created by jonny on 21/06/17.
 */
public class StateIsActive implements iConstraint {

    public boolean equate(iState state) {
        return state.isActive();
    }
}
