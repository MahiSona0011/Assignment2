package cst8218.sona0011.orbgame;

import cst8218.sona0011.orbgame.entity.Orb;
import cst8218.sona0011.orbgame.util.JsfUtil;
import cst8218.sona0011.orbgame.util.PaginationHelper;

import java.io.Serializable;
import java.util.ResourceBundle;
import jakarta.annotation.Resource;
import jakarta.inject.Named;
import jakarta.enterprise.context.SessionScoped;
import jakarta.faces.component.UIComponent;
import jakarta.faces.context.FacesContext;
import jakarta.faces.convert.Converter;
import jakarta.faces.convert.FacesConverter;
import jakarta.faces.model.DataModel;
import jakarta.faces.model.ListDataModel;
import jakarta.faces.model.SelectItem;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.PersistenceUnit;
import jakarta.transaction.UserTransaction;

/**
 * OrbController — JSF backing bean for the CRUD pages (List/View/Create/Edit).
 *
 * In simple terms:
 * - Keeps track of the “current” Orb the user is looking at or editing.
 * - Provides paged lists for the table screen (List.xhtml).
 * - Calls the JPA controller to actually create/update/delete rows.
 * - Shows success/error growls using JsfUtil and the Bundle messages.
 *
 * Why it’s @SessionScoped:
 * - We keep lightweight view state (current orb, paging index) across page
 *   navigations while the user is working in the UI.
 *
 * What you’ll find here:
 * - Navigation helpers like prepareList/prepareView/prepareCreate/prepareEdit.
 * - Actions like create/update/destroy and page controls next/previous.
 * - A JSF Converter so dropdowns/tables can turn ids ⇄ Orb objects.
 */
@Named("orbController")
@SessionScoped
public class OrbController implements Serializable {

    @Resource
    private UserTransaction utx = null;

    @PersistenceUnit(unitName = "my_persistence_unit")
    private EntityManagerFactory emf = null;

    private Orb current;
    private DataModel items = null;
    private OrbJpaController jpaController = null;
    private PaginationHelper pagination;
    private int selectedItemIndex;

    public OrbController() {
    }

    /**
     * Returns the Orb we’re working with right now. If none is selected yet,
     * create a fresh one so the Create form has something to bind to.
     */
    public Orb getSelected() {
        if (current == null) {
            current = new Orb();
            selectedItemIndex = -1;
        }
        return current;
    }

    /**
     * Lazily build the NetBeans-style JPA controller, wiring in the transaction
     * and EM factory provided by the container.
     */
    private OrbJpaController getJpaController() {
        if (jpaController == null) {
            jpaController = new OrbJpaController(utx, emf);
        }
        return jpaController;
    }

    /**
     * Paging helper for the List view — returns pages of 10 rows by default.
     */
    public PaginationHelper getPagination() {
        if (pagination == null) {
            pagination = new PaginationHelper(10) {

                @Override
                public int getItemsCount() {
                    return getJpaController().getOrbCount();
                }

                @Override
                public DataModel createPageDataModel() {
                    return new ListDataModel(
                        getJpaController().findOrbEntities(getPageSize(), getPageFirstItem())
                    );
                }
            };
        }
        return pagination;
    }

    /**
     * Navigate to the List page and rebuild the table model.
     */
    public String prepareList() {
        recreateModel();
        return "List";
    }

    /**
     * Navigate to the View page for the row the user clicked in the table.
     */
    public String prepareView() {
        current = (Orb) getItems().getRowData();
        selectedItemIndex = pagination.getPageFirstItem() + getItems().getRowIndex();
        return "View";
    }

    /**
     * Navigate to the Create page with a fresh Orb instance.
     */
    public String prepareCreate() {
        current = new Orb();
        selectedItemIndex = -1;
        return "Create";
    }

    /**
     * Persist the new Orb created on the form. Shows a friendly message and
     * resets the form on success; otherwise shows an error.
     */
    public String create() {
        try {
            getJpaController().create(current);
            JsfUtil.addSuccessMessage(ResourceBundle.getBundle("/Bundle").getString("OrbCreated"));
            return prepareCreate();
        } catch (Exception e) {
            JsfUtil.addErrorMessage(e, ResourceBundle.getBundle("/Bundle").getString("PersistenceErrorOccured"));
            return null;
        }
    }

    /**
     * Navigate to the Edit page for the selected table row.
     */
    public String prepareEdit() {
        current = (Orb) getItems().getRowData();
        selectedItemIndex = pagination.getPageFirstItem() + getItems().getRowIndex();
        return "Edit";
    }

    /**
     * Save changes made on the Edit page. Stays on View with a success toast
     * if everything worked; otherwise shows a clear error.
     */
    public String update() {
        try {
            getJpaController().edit(current);
            JsfUtil.addSuccessMessage(ResourceBundle.getBundle("/Bundle").getString("OrbUpdated"));
            return "View";
        } catch (Exception e) {
            JsfUtil.addErrorMessage(e, ResourceBundle.getBundle("/Bundle").getString("PersistenceErrorOccured"));
            return null;
        }
    }

    /**
     * Delete the currently selected row from the List table, then refresh the
     * list and stay on List.
     */
    public String destroy() {
        current = (Orb) getItems().getRowData();
        selectedItemIndex = pagination.getPageFirstItem() + getItems().getRowIndex();
        performDestroy();
        recreatePagination();
        recreateModel();
        return "List";
    }

    /**
     * Delete the current item, then try to show the next valid item’s View page.
     * If there are no items left, fall back to the List page.
     */
    public String destroyAndView() {
        performDestroy();
        recreateModel();
        updateCurrentItem();
        if (selectedItemIndex >= 0) {
            return "View";
        } else {
            // all items were removed - go back to list
            recreateModel();
            return "List";
        }
    }

    /**
     * Actually performs the delete and shows success/error messages.
     */
    private void performDestroy() {
        try {
            getJpaController().destroy(current.getId());
            JsfUtil.addSuccessMessage(ResourceBundle.getBundle("/Bundle").getString("OrbDeleted"));
        } catch (Exception e) {
            JsfUtil.addErrorMessage(e, ResourceBundle.getBundle("/Bundle").getString("PersistenceErrorOccured"));
        }
    }

    /**
     * After a delete, make sure our selected index is still valid.
     * If we fell off the end of the data, move back a page as needed.
     */
    private void updateCurrentItem() {
        int count = getJpaController().getOrbCount();
        if (selectedItemIndex >= count) {
            // selected index cannot be bigger than number of items:
            selectedItemIndex = count - 1;
            // go to previous page if last page disappeared:
            if (pagination.getPageFirstItem() >= count) {
                pagination.previousPage();
            }
        }
        if (selectedItemIndex >= 0) {
            current = getJpaController().findOrbEntities(1, selectedItemIndex).get(0);
        }
    }

    /**
     * DataModel backing the table. Built on demand from the PaginationHelper.
     */
    public DataModel getItems() {
        if (items == null) {
            items = getPagination().createPageDataModel();
        }
        return items;
    }

    /** Tell the List table to rebuild itself on next access. */
    private void recreateModel() {
        items = null;
    }

    /** Reset the paging helper so it recalculates counts/offsets next time. */
    private void recreatePagination() {
        pagination = null;
    }

    /** Advance one page in the List table. */
    public String next() {
        getPagination().nextPage();
        recreateModel();
        return "List";
    }

    /** Go back one page in the List table. */
    public String previous() {
        getPagination().previousPage();
        recreateModel();
        return "List";
    }

    /**
     * For multi-select components: turn the full entity list into SelectItems.
     */
    public SelectItem[] getItemsAvailableSelectMany() {
        return JsfUtil.getSelectItems(getJpaController().findOrbEntities(), false);
    }

    /**
     * For single-select components: turn the full entity list into SelectItems.
     */
    public SelectItem[] getItemsAvailableSelectOne() {
        return JsfUtil.getSelectItems(getJpaController().findOrbEntities(), true);
    }

    /**
     * Converter so JSF can map between String ids in the page and actual Orb objects.
     * This is used by dropdowns, tables with selection, etc.
     */
    @FacesConverter(forClass = Orb.class)
    public static class OrbControllerConverter implements Converter {

        @Override
        public Object getAsObject(FacesContext facesContext, UIComponent component, String value) {
            if (value == null || value.length() == 0) {
                return null;
            }
            OrbController controller = (OrbController) facesContext.getApplication().getELResolver()
                    .getValue(facesContext.getELContext(), null, "orbController");
            return controller.getJpaController().findOrb(getKey(value));
        }

        /** Turn the incoming id string into a Long key. */
        java.lang.Long getKey(String value) {
            java.lang.Long key;
            key = Long.valueOf(value);
            return key;
        }

        /** Format a Long id back into a String for the page. */
        String getStringKey(java.lang.Long value) {
            StringBuilder sb = new StringBuilder();
            sb.append(value);
            return sb.toString();
        }

        @Override
        public String getAsString(FacesContext facesContext, UIComponent component, Object object) {
            if (object == null) {
                return null;
            }
            if (object instanceof Orb) {
                Orb o = (Orb) object;
                return getStringKey(o.getId());
            } else {
                throw new IllegalArgumentException(
                    "object " + object + " is of type " + object.getClass().getName()
                    + "; expected type: " + Orb.class.getName()
                );
            }
        }
    }
}
