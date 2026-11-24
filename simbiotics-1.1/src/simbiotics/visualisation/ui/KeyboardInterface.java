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

package simbiotics.visualisation.ui;

import simbiotics.library.executables.*;
import simbiotics.plugs.interfaces.iExecutable;

import java.awt.*;
import java.awt.event.KeyEvent;
import java.util.HashMap;

/**
 * Created by jonny on 22/12/15.
 */
public class KeyboardInterface<tTarget> {

    public class Key {
        private int event_type;
        private char character;

        public Key(int event_type, char character){
            setEventType(event_type);
            setCharacter(character);
        }

        public int getEventType(){
            return event_type;
        }

        public void setEventType(int event_type){
            this.event_type = event_type;
        }

        public char getCharacter(){
            return character;
        }

        public void setCharacter(char character){
            this.character = character;
        }

        public boolean equals(Object o){
            Key k = (Key)o;
            return event_type == k.event_type && character == k.getCharacter();
        }

        public int hashCode(){
            return event_type * character;
        }

        public String toString(){
            return "event_type: " + event_type + "\tcharacter: " + character;
        }
    }

    private HashMap<Key, iExecutable> event_map = new HashMap<>();

    public KeyboardInterface(){
        KeyEventDispatcher keyEventDispatcher = new KeyEventDispatcher() {
            @Override
            public boolean dispatchKeyEvent(final KeyEvent e){
                execute(e);
                return false; // pass the KeyEvent to the next KeyEventDispatcher in the chain
            }
        };
        KeyboardFocusManager.getCurrentKeyboardFocusManager().addKeyEventDispatcher(keyEventDispatcher);

        load();
    }

    public void load(){
        ZStackController zstack_controller = new ZStackController();
        defineEventFunction(new Key(KeyEvent.KEY_TYPED, 'a'), new FinishExporters());
      //  defineEventFunction(new Key(KeyEvent.KEY_TYPED, 'q'), new ExportPopulationImage());
        defineEventFunction(new Key(KeyEvent.KEY_TYPED, 'q'), new ExportPNGImage());
        defineEventFunction(new Key(KeyEvent.KEY_TYPED, 'w'), new ExportGeometryImage());
        defineEventFunction(new Key(KeyEvent.KEY_TYPED, ' '), new ChangeColourScheme());
       // defineEventFunction(new Key(KeyEvent.KEY_TYPED, '1'), new Save());
       // defineEventFunction(new Key(KeyEvent.KEY_TYPED, '2'), new Load());
        defineEventFunction(new Key(KeyEvent.KEY_TYPED, '1'), new Pause());
        defineEventFunction(new Key(KeyEvent.KEY_TYPED, '0'), new Exit());
        defineEventFunction(new Key(KeyEvent.KEY_TYPED, 'i'), zstack_controller);
        defineEventFunction(new Key(KeyEvent.KEY_TYPED, 'o'), zstack_controller);
        defineEventFunction(new Key(KeyEvent.KEY_TYPED, 'k'), zstack_controller);
        defineEventFunction(new Key(KeyEvent.KEY_TYPED, 'l'), zstack_controller);
        defineEventFunction(new Key(KeyEvent.KEY_TYPED, ';'), zstack_controller);
        defineEventFunction(new Key(KeyEvent.KEY_TYPED, 'p'), zstack_controller);
    }

    public void execute(KeyEvent event){
        iExecutable executable = getEventFunction(generateKey(event));
        if(executable != null) executable.execute(event);
    }

    public Key generateKey(KeyEvent event){
        return new Key(event.getID(), event.getKeyChar());
    }

    public void defineEventFunction(Key key, iExecutable function){
        event_map.put(key, function);
    }

    public iExecutable getEventFunction(Key key){
        return event_map.get(key);
    }
}
