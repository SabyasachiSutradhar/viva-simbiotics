from kivy.app import App
from kivy.core.window import Window

from qWidgets import *
from qGrapher import *
from qTreeWidgets import *
from qOtherscreens import *
from qTutorial import *
from qColourManager import *
from qDescriptionManager import *
from qImageManager import *
from qSimulator import Simbiotics
from qParameterSweeper import *
from qGraphManager import *
from qWorkbenchManager import *
from qTreeManager import *
from qPopupManager import *
import qUtility
import qEventManager
from qEventManager import *

from kivy.uix.vkeyboard import VKeyboard
import time

class qKeyboardManager(object):
	
    holding_ctrl = False
    holding_alt = False
    holding_rshift = False
    have_shift = False
    
    copy_buffer = None
    
    buffer = []
    
    listening = False
    
    last_arrow = 0
    last_continue = 0
    last_paste = 0
    last_frozen = 0
    
    paste_cooldown = 250
    arrow_cooldown = 100
    freeze_time = 250
    
    def __init__(self, model_editor):
		self.model_editor = model_editor
			
    def emptyBuffers(self):
		self.copy_buffer = None
    
    def postContinue(self):
		data = {}
		data["button"] = "continue"
		data["life_span"] = 1
		qEventManager.postEvent(Event("my_continue", 'notification', 'pressed', data))
    
    def listenFor(self, duration):
		self.listening = True
		self.listen_duration = duration
		self.listen_time = int(round(time.time() * 1000))
						
    def _keyboard_closed(self):
		pass
        #self.model_editor._keyboard.unbind(on_key_down=self._on_keyboard_down)
        #self.model_editor._keyboard = None

    def freeze(self, time_in_millis):
		last_frozen = time_in_millis
	
    def _on_keyboard_down(self, keyboard, keycode, text, modifiers):
        if self.model_editor.current_popup:
			print self.model_editor.current_popup
			
        time_in_millis = int(round(time.time() * 1000))
        if self.listening:
			if time_in_millis < self.listen_time + self.listen_duration:
				self.buffer.append((keycode, text, modifiers))
			else:
				self.listening = False
			
        
        popup = self.model_editor.current_popup
        if popup:
			if not qUtility.isLibraryShowing(self.model_editor):
			#if type(popup) == SaveGeneralPopup or type(popup) == LoadGeneralPopup or type(popup) == OpenEditModelPopup:
				if not keycode[1] == "enter" and not keycode[1] == "escape":
					return
				
        if time_in_millis < self.last_frozen + self.freeze_time:
			return
			
        if keycode[1] == "ctrl":
			self.holding_ctrl = True
        if keycode[0] == 308:
			self.holding_alt = True
        if keycode[0] == 303:
			self.holding_rshift = True
			
        if keycode[1] == "q" and self.holding_ctrl and self.holding_alt:
			self.model_editor.refresh()
			self.model_editor.renderConfig()
			self.model_editor.renderModel()
			self.model_editor.ensureScreen()
        if keycode[1] == "w" and self.holding_ctrl and self.holding_alt:
			self.model_editor.loadExampleBenchByName("tut4_bench.json")
			self.model_editor.renderConfig()
			self.model_editor.renderModel()
			self.model_editor.ensureScreen()
        if keycode[1] == "enter":
			if qUtility.isAPopupOtherThanLibrary(self.model_editor):
				qEventManager.postEvent(Event("nagivate_enter", "task", keycode[1], {'task':'select_yes'}))
				
        if App.get_running_app().root.current is not "model_edit":
			return
        
		
        code = keycode[0]
        key = keycode[1]
        
        if self.holding_ctrl:
			
			## NEW/LOAD/EDIT
			if key == "n":
				qEventManager.postEvent(Event("open_new", 'task', "new_menu", {}))
			if key == "l":
				qEventManager.postEvent(Event("open_load", 'task', "load_menu", {}))
			if key == "e":
				qEventManager.postEvent(Event("open_edit", 'task', "edit_menu", {}))
			
			## FIND/SEARCH
			if keycode[1] == "f":
				self.model_editor.openSearch({'mode':'all'})	
				self.freeze(time_in_millis)
			if keycode[1] == "d":
				self.model_editor.openSearch({'mode':'roots'})		
				self.freeze(time_in_millis)
			
			## SAVING
			if keycode[1] == "s":
				if self.holding_alt:
					self.model_editor.saveAllChangesAs()
				else:
					self.model_editor.saveAllChanges()
					
			## ALLOW COPY AND PASTING OF MODULES IF NOT TEXT INPUT IS FOCUSSED
			if not self.model_editor.display_manager.selected_text_input:
				if keycode[1] == "c":
						self.copyCurrentModule()
				if keycode[1] == "v":
						self.pasteModule()
						
			## RUNNING THE MODEL			
			if keycode[1] == "r":
				if self.holding_alt:
					self.model_editor.runAndAnalyseMultiGraph(None)
				else:
					self.model_editor.runModel()
				
			
		
        if keycode[1] == "delete":
			
			## if the 'check remove' dialog is open then don't load another
			if hasattr(self.model_editor, "current_popup"):
				if hasattr(self.model_editor.current_popup, "key"):
					print self.model_editor.current_popup.key
					if self.model_editor.current_popup.key == "check_remove":
						return
					
			if self.holding_ctrl or self.holding_rshift:
				self.model_editor.removeModule()
			else:
				self.model_editor.removeModuleCheck()		
		
		
        if keycode[1] == "escape":
			self.copy_buffer = None
			qEventManager.clearDialogs()
			qEventManager.clearEvents()
			self.model_editor.pressedEscape()
			
        if keycode[1] == "1" and self.holding_ctrl:
			self.model_editor.open_popup("filebar_config", "Workbench")
        if keycode[1] == "2" and self.holding_ctrl:
			self.model_editor.open_popup("filebar_config", "Config")
        if keycode[1] == "3" and self.holding_ctrl:
			self.model_editor.open_popup("filebar_config", "Model")
        if keycode[1] == "4" and self.holding_ctrl:
			self.model_editor.open_popup("filebar_config", "Graphs")
        if keycode[1] == "5" and self.holding_ctrl:
			self.model_editor.open_popup("filebar_config", "Parameter Sweep")
			
					
				
			
		## F1	
        if keycode[0] == 282:
			if self.model_editor.display_manager.selected_text_input:
				qEventManager.postEvent(Event("openbindings", 'task', "focus_bindings", {}))
        
        ## F2
        if keycode[0] == 283:
			if self.model_editor.display_manager.selected_text_input:
				qEventManager.postEvent(Event("openbindings", 'task', "focus_binding_library", {}))
        
        ## F3
        if keycode[0] == 284:
			if self.model_editor.display_manager.selected_text_input:
				qEventManager.postEvent(Event("openbindings", 'task', "focus_property_value", {}))
        
        
        if keycode[1] == "tab":
			qEventManager.postEvent(Event("focus_text", 'task', "focus_textinput", {}))
        if keycode[1] == "pageup" or keycode[1] == "pagedown":
			qEventManager.postEvent(Event("my_event", 'task', keycode[1], {}))
        if keycode[1] == "a":
			data = {}
			data["conditions"] = "added(world)"
			data["actions"] = "show(popup(add_cells))"
			data["life_span"] = 10
			qEventManager.postEvent(Event("my_event", 'trigger', 'wait_for_event', data))

 
        arrow_keys = ["up","down","left","right"]
        if keycode[1] in arrow_keys:
			if not self.isChilled(time_in_millis, self.last_arrow, self.arrow_cooldown):
				return
			self.last_arrow = time_in_millis
			qEventManager.postEvent(Event("arrowkey", "task", keycode[1], {}))
        if keycode[1] == "enter" or keycode[1] == "spacebar":
			
		
			if not self.isChilled(time_in_millis, self.last_continue, self.paste_cooldown*4):
				return
				
			self.last_continue = time_in_millis
			data = {}
			data["button"] = "continue"
			data["life_span"] = 1
			qEventManager.postEvent(Event("my_continue", 'notification', 'pressed', data))
        if keycode[1] == "enter":
			if self.holding_ctrl:
				qEventManager.postEvent(Event("nagivate_enter", "task", keycode[1], {'task':'open_library'}))
				return
			if self.holding_ctrl and not self.model_editor.search_box and not qUtility.isLibraryShowing(self.model_editor):
				qEventManager.postEvent(Event("nagivate_enter", "task", keycode[1], {'task':'open_node'}))
			if self.model_editor.search_box and not qUtility.isLibraryShowing(self.model_editor):
				if self.model_editor.search_box.mode == "roots":
					qEventManager.postEvent(Event("searchlist_select", "task", keycode[1], {}))
				if self.model_editor.search_box.mode == "interface":
					qEventManager.postEvent(Event("interface_search", "task", keycode[1], {'task':'interface_search'}))
				else:
					self.model_editor.closeSearchBox()
					qEventManager.postEvent(Event("searchlist_select", "task", keycode[1], {'task':'focus_node'}))
			if qUtility.isLibraryShowing(self.model_editor) and not self.model_editor.search_box:
				qEventManager.postEvent(Event("nagivate_enter", "task", keycode[1], {'task':'select_module'}))
			if self.model_editor.search_box and qUtility.isLibraryShowing(self.model_editor):
				qEventManager.postEvent(Event("library_select", "task", keycode[1], {'task':'select_library_module'}))
				
        self.model_editor.displayInfo()
        
    def _on_keyboard_up(self, keyboard, keycode):
        if keycode[1] == "ctrl":
			self.holding_ctrl = False
        if keycode[0] == 308:
			self.holding_alt = False
        if keycode[0] == 303:
			self.holding_rshift = False
        self.model_editor.displayInfo()
   
   
    def copyCurrentModule(self):
		
		## if viewing new module popup, exit
		if self.inNewModulePopup():
			return
			
		## if no node selected, exit
		screen = self.model_editor
		if not screen.selected:
			return
		
		module_id = screen.selected.text
		full_path = screen.selected.path+screen.selected.text
		#if screen.isModelConfigOrARootModule(module_id, full_path):
		if not qUtility.isLibraryModuleOrInnerHub(screen):
			return
		
		screen.remove_bubble()
		
		## grab the module object to be copied
		original = screen.tree_manager.getEntry(full_path)
		
		## get the module name (the actual ID of the module, not the display name)
		module_name = screen.module_names.get(module_id)
		if not module_name:
			module_name = self.model_editor.resolveModuleTypeName(full_path, module_id)
			
		## make a copy of the original module object and store it in the copy buffer
		the_copy = copy.deepcopy(original)
		self.copy_buffer = CopyBuffer(the_copy, screen.selected.path, module_name)
		
		## display info to user
		self.model_editor.last_action = "Copied module [ "+screen.selected.path +" -> "+module_id+" ]"	

			
    def isChilled(self, time_in_millis, last_time, period):
		if time_in_millis > last_time + period:
			return True
		return False
			
    def pasteModule(self):		
		time_in_millis = int(round(time.time() * 1000))
		
		## if no node selected, exit
		screen = self.model_editor
		if not screen.selected:
			return
						
		## if nothing in the copy buffer, exit
		if not self.copy_buffer:
			return
			
		module_id = screen.selected.text
		full_path = screen.selected.path+screen.selected.text
		if screen.isModelOrConfig(module_id, full_path):
			return
			
		## if ctrl isn't pressed, exit
		#if not self.holding_ctrl:
		#	return
			
		## if cooldown hasn't finished
		if not self.isChilled(time_in_millis, self.last_paste, self.paste_cooldown):
			return
			
		## if viewing new module popup, exit
		if self.inNewModulePopup():
			return
		
		screen.remove_bubble()
			
		## get the id and path of the selected node
		target_id = screen.selected.text
		target_path = screen.selected.path
		
		## get the parents of the previous module, and the currently selected module
		new_parent = screen.selected.path.split("/")[-2]
		old_parent = self.copy_buffer.path.split("/")[-2]
		
		## resolve target (destination to paste) as the same if you've selected a root module, or one of its children - either way it resolves to the root (such as behaviours, morphologies etc)
		target = None
		if target_id == old_parent:
			target = target_path+target_id
		if new_parent == old_parent:
			target = target_path[:-1]
			
		## if a target to paste into was found, then paste it
		if target:
			self.last_paste = time_in_millis
			self.pasteIt(target)
		
    def pasteIt(self, target):
		the_copy = self.copy_buffer.obj
		screen = self.model_editor
		module_id = the_copy.get("id")
		tree_manager = self.model_editor.tree_manager
		n = 0
		
		## if no node selected to paste into
		if not screen.selected:
			return
			
		## update the module display name
		name = module_id
		target_sub_path = "/".join(target.split("/"))+"/"
		target_module = target.split("/")[-1]
		while self.model_editor.tree_manager.alreadyExistsInPath(name, target_sub_path, target_module, self.model_editor.master_tree):
			stripped_name = ""
			if "_" in name:
				name_tokens = name.split("_")
				if len(name_tokens) > 1:
					for i in range(len(name_tokens)):
						if name_tokens[i].isdigit():
							break
						stripped_name += name_tokens[i] +"_"
				else:
					stripped_name = name_tokens[0]+"_"
				name = stripped_name
			if not name.endswith("_"):
				name = name+"_"
			name = name+str(n)
			n += 1
		
		copy_tree = copy.deepcopy(the_copy)
		
		## update the 'id' field of the module
		for aId, aParent in self.model_editor.parents.iteritems():
			if tree_manager.getEntryDataFrom(aId, copy_tree) == module_id:
				tree_manager.updateEntryIn(aId, name, copy_tree.get('data'))
				
			
		copy_tree['id'] = name	
		self.model_editor.last_action = "Pasted"
		self.model_editor.target_node = target
		self.model_editor.addModuleToByCopy(module_id, copy_tree, name)
		self.model_editor.last_action = "Pasted module ["+screen.selected.path +" -> "+module_id+"]"
		self.copy_buffer = CopyBuffer(copy_tree, self.copy_buffer.path, self.copy_buffer.module_type)
		
		self.model_editor.tree_manager.selectNodeByNameAndPath(name, target, self.model_editor.model_edit_tree_obj)
		
		
    def inNewModulePopup(self):
		popup = self.model_editor.current_popup
		if popup:
			if hasattr(popup, "popup_id"):
				if popup.popup_id == "add_module_popup":
					return True
		return False
		

			
class CopyBuffer(object):
	def __init__(self, obj, path, module_type):
		self.obj = obj
		self.path = path
		self.module_type = module_type
		
