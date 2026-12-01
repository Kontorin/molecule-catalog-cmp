// Reduce the downloaded JSON before the window decodes it into Kotlin DTOs.
function isRecord(value) {
    return value !== null && typeof value === "object" && !Array.isArray(value);
}

function select(value, fields) {
    if (!isRecord(value)) return value;
    return Object.fromEntries(fields.map(field => [field, value[field]]));
}

function molecule(value) {
    if (!isRecord(value)) return value;
    return {
        molecule_chembl_id: value.molecule_chembl_id,
        pref_name: value.pref_name,
        molecule_properties: select(value.molecule_properties, ["full_molformula", "full_mwt"]),
        molecule_hierarchy: select(value.molecule_hierarchy, ["parent_chembl_id"]),
    };
}

function page(value) {
    if (!isRecord(value)) return value;
    return {
        molecules: Array.isArray(value.molecules) ? value.molecules.map(molecule) : value.molecules,
        page_meta: select(value.page_meta, ["total_count", "next"]),
    };
}

const catalogIds = new Set();
let catalogSize = 0;

function appendPage(ids) {
    const start = catalogSize;
    const accepted = [];
    ids.forEach((id, index) => {
        if (catalogIds.has(id)) return;
        catalogIds.add(id);
        accepted.push(index);
    });
    catalogSize += accepted.length;
    return { start, accepted };
}

self.onmessage = ({ data }) => {
    try {
        const response = JSON.parse(data.slice(1));
        const kind = data[0];
        const result = kind === "a" ? appendPage(response) : kind === "p" ? page(response) : molecule(response);
        self.postMessage("+" + JSON.stringify(result));
    } catch (error) {
        self.postMessage("-" + error.message);
    }
};
