import React, { useEffect, useState } from 'react';
import {
  AlertTriangle,
  Archive,
  Download,
  Edit3,
  FileSpreadsheet,
  ImagePlus,
  Layers,
  Plus,
  Save,
  Trash2,
  Upload,
  X,
} from 'lucide-react';
import { useRoastRush } from '../../../context/RoastRushContext';
import { formatVnd } from '../../../utils/format';
import { GrindOption, ProcessMethod, Product, RoastLevel } from '../../../types/domain.types';
import { CustomDropdown, DropdownOption } from '../../../components/common/CustomDropdown';
import { PaginationBar } from '../../../components/common/PaginationBar';
import { useDebounce } from '../../../hooks/useDebounce';
import { adminApi, ProductImportResultDto } from '../api/admin.api';

const PRODUCT_CATEGORY_OPTIONS: DropdownOption<string>[] = [
  { value: 'SINGLE_ORIGIN', label: 'Single Origin Micro-lot' },
  { value: 'ESPRESSO_BLEND', label: 'Espresso Blend' },
  { value: 'DRIP_BAG', label: 'Hộp Drip Bag' },
  { value: 'COLD_BREW', label: 'Cold Brew' },
  { value: 'EQUIPMENT', label: 'Dụng cụ pha chế' },
];

const ROAST_LEVEL_OPTIONS: DropdownOption<RoastLevel>[] = [
  { value: RoastLevel.LIGHT, label: 'Light Roast (Pour Over / V60)' },
  { value: RoastLevel.MEDIUM_LIGHT, label: 'Medium-Light Roast' },
  { value: RoastLevel.MEDIUM, label: 'Medium Roast (Cân bằng)' },
  { value: RoastLevel.MEDIUM_DARK, label: 'Medium-Dark Roast' },
  { value: RoastLevel.DARK, label: 'Dark Roast (Phin / Cold Brew)' },
];

const PROCESS_METHOD_OPTIONS: DropdownOption<ProcessMethod>[] = [
  { value: ProcessMethod.WASHED, label: 'Washed (Chế biến ướt)' },
  { value: ProcessMethod.NATURAL, label: 'Natural (Phơi tự nhiên)' },
  { value: ProcessMethod.HONEY, label: 'Honey Process (Mật ong)' },
  { value: ProcessMethod.ANAEROBIC_FERMENTATION, label: 'Anaerobic Fermentation (Yếm khí)' },
  { value: ProcessMethod.CARBONIC_MACERATION, label: 'Carbonic Maceration' },
];

const GRIND_OPTIONS: DropdownOption<string>[] = [
  { value: GrindOption.WHOLE_BEAN, label: 'Nguyên hạt (Whole Bean)' },
  { value: GrindOption.POUR_OVER_V60, label: 'Xay V60 / Filter' },
  { value: GrindOption.ESPRESSO, label: 'Xay Espresso' },
  { value: GrindOption.FRENCH_PRESS, label: 'Xay French Press' },
  { value: GrindOption.VIETNAMESE_PHIN, label: 'Xay Phin' },
];

interface AdminProductsTabProps {
  searchKeyword: string;
}

type ProductStatusFilter = 'ALL' | 'ACTIVE' | 'INACTIVE';

export const AdminProductsTab: React.FC<AdminProductsTabProps> = ({ searchKeyword }) => {
  const {
    showToast,
    updateProductStock,
    updateProductPriceAndStatus,
    createNewProduct,
    reloadStorefrontData,
  } = useRoastRush();

  const [onlyLowStock, setOnlyLowStock] = useState(false);
  const [statusFilter, setStatusFilter] = useState<ProductStatusFilter>('ALL');
  const [page, setPage] = useState(0);
  const [pageSize, setPageSize] = useState(5);
  const [pagedProducts, setPagedProducts] = useState<Product[]>([]);
  const [totalElements, setTotalElements] = useState(0);
  const [isLoading, setIsLoading] = useState(false);
  const [reloadTick, setReloadTick] = useState(0);
  const debouncedKeyword = useDebounce(searchKeyword, 300);

  // Add New Product Form State
  const [showAddModal, setShowAddModal] = useState(false);
  const [newName, setNewName] = useState('');
  const [newOrigin, setNewOrigin] = useState('Ethiopia');
  const [newRegion, setNewRegion] = useState('Yirgacheffe');
  const [newVarietal, setNewVarietal] = useState('Heirloom');
  const [newAltitude, setNewAltitude] = useState('2,100m');
  const [newSca, setNewSca] = useState('88.5');
  const [newPrice, setNewPrice] = useState('550000');
  const [newStock, setNewStock] = useState('30');
  const [newDesc, setNewDesc] = useState('Hương hoa nhài, đào trắng và cam Bergamot thanh khiết.');
  const [newNotes, setNewNotes] = useState('Jasmine, Peach, Bergamot');
  const [newRoast, setNewRoast] = useState<RoastLevel>(RoastLevel.LIGHT);
  const [newProcess, setNewProcess] = useState<ProcessMethod>(ProcessMethod.WASHED);
  const [newProductSkuCode, setNewProductSkuCode] = useState('');
  const [newCategory, setNewCategory] = useState('SINGLE_ORIGIN');
  const [newSupplier, setNewSupplier] = useState('RoastRush Micro-Roastery');
  const [newThumbnailUrl, setNewThumbnailUrl] = useState('');
  const [isUploadingNewImg, setIsUploadingNewImg] = useState(false);
  const [isImportingCsv, setIsImportingCsv] = useState(false);
  const [importSummary, setImportSummary] = useState<ProductImportResultDto | null>(null);

  // Slide-over Edit Product Drawer State
  const [editingProduct, setEditingProduct] = useState<Product | null>(null);
  const [editName, setEditName] = useState('');
  const [editOrigin, setEditOrigin] = useState('');
  const [editRegion, setEditRegion] = useState('');
  const [editSca, setEditSca] = useState('');
  const [editRoast, setEditRoast] = useState<RoastLevel>(RoastLevel.LIGHT);
  const [editProcess, setEditProcess] = useState<ProcessMethod>(ProcessMethod.WASHED);
  const [editPrice, setEditPrice] = useState('');
  const [editStock, setEditStock] = useState('');
  const [editDesc, setEditDesc] = useState('');
  const [editCategory, setEditCategory] = useState('SINGLE_ORIGIN');
  const [editSupplier, setEditSupplier] = useState('');
  const [editThumbnailUrl, setEditThumbnailUrl] = useState('');
  const [isUploadingEditImg, setIsUploadingEditImg] = useState(false);

  // Multi-SKU addition inside Drawer
  const [newSkuCode, setNewSkuCode] = useState('');
  const [newSkuWeight, setNewSkuWeight] = useState('500');
  const [newSkuGrind, setNewSkuGrind] = useState<string>(GrindOption.POUR_OVER_V60);
  const [newSkuPrice, setNewSkuPrice] = useState('');
  const [newSkuStock, setNewSkuStock] = useState('15');
  const [skuBusyId, setSkuBusyId] = useState<string | null>(null);

  useEffect(() => {
    setPage(0);
  }, [debouncedKeyword, onlyLowStock, statusFilter, pageSize]);

  useEffect(() => {
    let cancelled = false;
    setIsLoading(true);
    adminApi
      .getAdminProductsPage({
        page,
        size: pageSize,
        keyword: debouncedKeyword,
        active: statusFilter,
        lowStockOnly: onlyLowStock,
        sort: 'UPDATED_DESC',
      })
      .then((res) => {
        if (!cancelled && res.success && res.data) {
          setPagedProducts(res.data.content);
          setTotalElements(res.data.totalElements);
        }
      })
      .catch(() => {
        if (!cancelled) {
          setPagedProducts([]);
          setTotalElements(0);
        }
      })
      .finally(() => {
        if (!cancelled) setIsLoading(false);
      });
    return () => {
      cancelled = true;
    };
  }, [page, pageSize, debouncedKeyword, statusFilter, onlyLowStock, reloadTick]);

  const syncAfterChange = (updated?: Product) => {
    if (updated && editingProduct?.id === updated.id) {
      setEditingProduct(updated);
    }
    setReloadTick((t) => t + 1);
    void reloadStorefrontData();
  };

  const openEditDrawer = (p: Product) => {
    const sku = p.skus[0];
    setEditingProduct(p);
    setEditName(p.name);
    setEditOrigin(p.coffeeMetadata.originCountry);
    setEditRegion(p.coffeeMetadata.region);
    setEditSca(String(p.coffeeMetadata.cuppingScore));
    setEditRoast(p.coffeeMetadata.roastLevel);
    setEditProcess(p.coffeeMetadata.processMethod);
    setEditPrice(String(sku.basePriceVnd));
    setEditStock(String(sku.availableStock));
    setEditDesc(p.shortDescription);
    setEditCategory(p.category || 'SINGLE_ORIGIN');
    setEditSupplier(p.supplierName || 'RoastRush Micro-Roastery');
    setEditThumbnailUrl(p.thumbnailUrl);
    setNewSkuCode(`${sku.skuCode.split('-')[0] || 'RR'}-500G-V60-${Math.floor(10 + Math.random() * 89)}`);
    setNewSkuPrice(String(Math.round(sku.basePriceVnd * 1.9)));
  };

  const handleImageUpload = async (
    file: File | undefined,
    mode: 'NEW' | 'EDIT'
  ) => {
    if (!file) return;
    if (mode === 'NEW') setIsUploadingNewImg(true);
    else setIsUploadingEditImg(true);

    try {
      const res = await adminApi.uploadProductImageApi(file);
      if (res.success && res.data?.url) {
        if (mode === 'NEW') setNewThumbnailUrl(res.data.url);
        else setEditThumbnailUrl(res.data.url);
        showToast('success', `Đã tải lên ảnh "${res.data.filename}" thành công.`);
      }
    } catch {
      showToast('error', 'Tải ảnh thất bại. Vui lòng chọn tệp JPG, PNG hoặc WEBP tối đa 5MB.');
    } finally {
      if (mode === 'NEW') setIsUploadingNewImg(false);
      else setIsUploadingEditImg(false);
    }
  };

  const handleSaveEditDrawer = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!editingProduct) return;
    try {
      const res = await adminApi.updateProductApi(editingProduct.id, {
        name: editName.trim() || editingProduct.name,
        originCountry: editOrigin.trim(),
        region: editRegion.trim(),
        cuppingScore: parseFloat(editSca) || editingProduct.coffeeMetadata.cuppingScore,
        roastLevel: editRoast,
        processMethod: editProcess,
        basePriceVnd: Number.isNaN(parseInt(editPrice, 10))
          ? editingProduct.skus[0]?.basePriceVnd || 100000
          : Math.max(1000, parseInt(editPrice, 10)),
        availableStock: Number.isNaN(parseInt(editStock, 10))
          ? editingProduct.skus[0]?.availableStock ?? 0
          : Math.max(0, parseInt(editStock, 10)),
        shortDescription: editDesc.trim(),
        category: editCategory,
        supplierName: editSupplier.trim(),
        thumbnailUrl: editThumbnailUrl.trim() || editingProduct.thumbnailUrl,
      });
      if (res.success) {
        showToast('success', 'Đã lưu chi tiết sản phẩm & ảnh đại diện.');
        setEditingProduct(null);
        syncAfterChange();
      }
    } catch {
      showToast('error', 'Không thể cập nhật thông tin sản phẩm.');
    }
  };

  const handleAddProductSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!newName.trim() || !newOrigin.trim() || !newRegion.trim()) {
      showToast('warn', 'Vui lòng nhập đầy đủ Tên sản phẩm, Quốc gia và Vùng trồng.');
      return;
    }
    const ok = await createNewProduct({
      name: newName.trim(),
      originCountry: newOrigin.trim(),
      region: newRegion.trim(),
      varietal: newVarietal.trim(),
      altitudeMasl: newAltitude.trim(),
      cuppingScore: parseFloat(newSca) || 88.0,
      basePriceVnd: parseInt(newPrice, 10) || 450000,
      availableStock: Number.isNaN(parseInt(newStock, 10)) ? 25 : Math.max(0, parseInt(newStock, 10)),
      shortDescription: newDesc.trim(),
      tastingNotes: newNotes.split(',').map((s) => s.trim()).filter(Boolean),
      roastLevel: newRoast,
      processMethod: newProcess,
      skuCode: newProductSkuCode.trim() || undefined,
      category: newCategory,
      supplierName: newSupplier.trim() || 'RoastRush Micro-Roastery',
      thumbnailUrl: newThumbnailUrl.trim(),
    });
    if (!ok) return;
    setNewName('');
    setNewProductSkuCode('');
    setNewThumbnailUrl('');
    setShowAddModal(false);
    syncAfterChange();
  };

  const handleDiscontinue = async (product: Product) => {
    try {
      if (product.active) {
        const res = await adminApi.discontinueProductApi(product.id);
        if (res.success) {
          showToast('warn', `Đã ngừng kinh doanh "${product.name}".`);
          syncAfterChange(res.data);
        }
      } else {
        await updateProductPriceAndStatus(product.id, product.skus[0].basePriceVnd, true);
        syncAfterChange();
      }
    } catch {
      showToast('error', 'Không thể cập nhật trạng thái kinh doanh sản phẩm.');
    }
  };

  const handleAddSkuVariant = async () => {
    if (!editingProduct || !newSkuCode.trim()) return;
    setSkuBusyId('ADD');
    try {
      const res = await adminApi.addProductSkuApi(editingProduct.id, {
        skuCode: newSkuCode.trim().toUpperCase(),
        weightGrams: parseInt(newSkuWeight, 10) || 500,
        grindOption: newSkuGrind,
        basePriceVnd: parseInt(newSkuPrice, 10) || editingProduct.skus[0].basePriceVnd,
        availableStock: parseInt(newSkuStock, 10) || 10,
      });
      if (res.success && res.data) {
        showToast('success', 'Đã thêm biến thể SKU mới.');
        setNewSkuCode('');
        syncAfterChange(res.data);
      }
    } catch {
      showToast('error', 'Không thể thêm biến thể SKU (kiểm tra mã SKU bị trùng).');
    } finally {
      setSkuBusyId(null);
    }
  };

  const handleUpdateSkuVariant = async (
    skuId: string,
    basePriceVnd: number,
    availableStock: number
  ) => {
    if (!editingProduct) return;
    setSkuBusyId(skuId);
    try {
      const res = await adminApi.updateProductSkuApi(editingProduct.id, skuId, {
        basePriceVnd,
        availableStock,
      });
      if (res.success && res.data) {
        showToast('success', 'Đã cập nhật giá & tồn kho SKU.');
        syncAfterChange(res.data);
      }
    } catch {
      showToast('error', 'Không thể cập nhật biến thể SKU.');
    } finally {
      setSkuBusyId(null);
    }
  };

  const handleDeleteSkuVariant = async (skuId: string) => {
    if (!editingProduct) return;
    setSkuBusyId(skuId);
    try {
      const res = await adminApi.deleteProductSkuApi(editingProduct.id, skuId);
      if (res.success && res.data) {
        showToast('warn', 'Đã xóa biến thể SKU.');
        syncAfterChange(res.data);
      }
    } catch {
      showToast('error', 'Không thể xóa biến thể SKU cuối cùng đang hoạt động.');
    } finally {
      setSkuBusyId(null);
    }
  };

  return (
    <>
      <div className="bg-white rounded-2xl border border-stone-200 p-6 shadow-sm space-y-5">
        <div className="flex flex-wrap items-center justify-between gap-4">
          <div>
            <h2 className="text-base font-bold text-stone-900">Danh mục Hạt Cà Phê Đặc Sản (SCA 85+)</h2>
            <p className="text-xs text-stone-500">
              Phân trang phía máy chủ, tải ảnh sản phẩm thật, quản lý biến thể SKU (250g/500g/1kg) &amp; khóa lạc quan @Version
            </p>
          </div>

          <div className="flex flex-wrap items-center gap-2">
            {(
              [
                { id: 'ALL', label: 'Tất cả' },
                { id: 'ACTIVE', label: 'Đang bán' },
                { id: 'INACTIVE', label: 'Ngừng kinh doanh' },
              ] as Array<{ id: ProductStatusFilter; label: string }>
            ).map((s) => (
              <button
                key={s.id}
                type="button"
                onClick={() => {
                  setStatusFilter(s.id);
                  setPage(0);
                }}
                className={`px-3 py-2 rounded-xl text-xs font-bold border transition ${
                  statusFilter === s.id
                    ? 'bg-stone-900 border-stone-900 text-white'
                    : 'bg-white border-stone-200 text-stone-600 hover:bg-stone-50'
                }`}
              >
                {s.label}
              </button>
            ))}

            <button
              type="button"
              onClick={() => {
                setOnlyLowStock(!onlyLowStock);
                setPage(0);
              }}
              className={`inline-flex items-center gap-1.5 px-3 py-2 rounded-xl text-xs font-bold border transition ${
                onlyLowStock
                  ? 'bg-amber-50 border-amber-300 text-amber-900'
                  : 'bg-white border-stone-200 text-stone-600 hover:bg-stone-50'
              }`}
            >
              <AlertTriangle className="w-3.5 h-3.5 text-amber-600" />
              <span>Lọc sắp hết kho (&lt; 30 túi)</span>
            </button>

            <button
              type="button"
              onClick={async () => {
                try {
                  const blob = await adminApi.downloadProductImportTemplateApi();
                  const url = URL.createObjectURL(blob);
                  const a = document.createElement('a');
                  a.href = url;
                  a.download = 'roastrush-products-template.csv';
                  a.click();
                  URL.revokeObjectURL(url);
                } catch {
                  showToast('error', 'Không thể tải tệp CSV mẫu.');
                }
              }}
              className="inline-flex items-center gap-1.5 px-3 py-2 rounded-xl border border-stone-200 bg-white hover:border-amber-800 text-stone-700 text-xs font-bold transition"
              title="Tải file CSV mẫu để đối tác điền sản phẩm hàng loạt"
            >
              <FileSpreadsheet className="w-4 h-4 text-amber-800" />
              <span>CSV mẫu</span>
            </button>

            <label className="inline-flex items-center gap-1.5 px-3 py-2 rounded-xl border border-stone-200 bg-white hover:border-amber-800 text-stone-700 text-xs font-bold cursor-pointer transition">
              <Upload className="w-4 h-4 text-emerald-700" />
              <span>{isImportingCsv ? 'Đang import...' : 'Import CSV'}</span>
              <input
                type="file"
                accept=".csv,text/csv"
                className="hidden"
                disabled={isImportingCsv}
                onChange={async (e) => {
                  const file = e.target.files?.[0];
                  e.target.value = '';
                  if (!file) return;
                  setIsImportingCsv(true);
                  try {
                    const res = await adminApi.importProductsCsvApi(file);
                    if (res.success && res.data) {
                      setImportSummary(res.data);
                      showToast(
                        res.data.importedCount > 0 ? 'success' : 'warn',
                        `Import CSV: ${res.data.importedCount}/${res.data.totalRows} sản phẩm thành công.`
                      );
                      syncAfterChange();
                    }
                  } catch {
                    showToast('error', 'Import CSV thất bại. Kiểm tra lại định dạng tệp.');
                  } finally {
                    setIsImportingCsv(false);
                  }
                }}
              />
            </label>

            <button
              type="button"
              onClick={async () => {
                try {
                  const blob = await adminApi.exportProductsCsvApi({
                    keyword: debouncedKeyword,
                    active: statusFilter,
                  });
                  const url = URL.createObjectURL(blob);
                  const a = document.createElement('a');
                  a.href = url;
                  a.download = 'roastrush-products.csv';
                  a.click();
                  URL.revokeObjectURL(url);
                } catch {
                  showToast('error', 'Không thể xuất CSV danh mục sản phẩm.');
                }
              }}
              className="inline-flex items-center gap-1.5 px-3 py-2 rounded-xl border border-stone-200 bg-white hover:border-amber-800 text-stone-700 text-xs font-bold transition"
            >
              <Download className="w-4 h-4 text-stone-600" />
              <span>Xuất CSV</span>
            </button>

            <button
              type="button"
              onClick={() => setShowAddModal(!showAddModal)}
              className="inline-flex items-center gap-1.5 px-4 py-2 rounded-xl bg-amber-800 hover:bg-amber-900 text-white text-xs font-bold transition shadow-sm"
            >
              <Plus className="w-4 h-4" />
              <span>Thêm sản phẩm mới</span>
            </button>
          </div>
        </div>

        {importSummary && (
          <div className="p-4 rounded-2xl border border-emerald-200 bg-emerald-50/70 text-xs space-y-1.5">
            <div className="flex items-center justify-between">
              <strong className="text-emerald-900">
                Kết quả Import CSV: {importSummary.importedCount} thành công • {importSummary.skippedCount} bỏ qua (Tổng {importSummary.totalRows} dòng)
              </strong>
              <button
                type="button"
                onClick={() => setImportSummary(null)}
                className="text-stone-500 hover:text-stone-800 font-bold"
              >
                Đóng
              </button>
            </div>
            {importSummary.errors.length > 0 && (
              <ul className="list-disc pl-5 text-rose-700 space-y-0.5 max-h-28 overflow-y-auto">
                {importSummary.errors.map((err, i) => (
                  <li key={i}>{err}</li>
                ))}
              </ul>
            )}
          </div>
        )}

        {showAddModal && (
          <form
            onSubmit={handleAddProductSubmit}
            className="p-5 rounded-2xl bg-stone-50 border border-stone-200 space-y-4 text-xs"
          >
            <h3 className="text-sm font-bold text-stone-900">Thêm dòng hạt Cà phê Đặc sản mới</h3>
            <div className="grid grid-cols-1 sm:grid-cols-3 gap-3">
              <div>
                <label className="font-semibold text-stone-700 block mb-1">Tên sản phẩm *</label>
                <input
                  type="text"
                  required
                  value={newName}
                  onChange={(e) => setNewName(e.target.value)}
                  placeholder="VD: Kenya Nyeri AA Top"
                  className="w-full px-3 py-2 rounded-lg border border-stone-300 bg-white"
                />
              </div>
              <div>
                <label className="font-semibold text-stone-700 block mb-1">Quốc gia</label>
                <input
                  type="text"
                  value={newOrigin}
                  onChange={(e) => setNewOrigin(e.target.value)}
                  className="w-full px-3 py-2 rounded-lg border border-stone-300 bg-white"
                />
              </div>
              <div>
                <label className="font-semibold text-stone-700 block mb-1">Vùng trồng</label>
                <input
                  type="text"
                  value={newRegion}
                  onChange={(e) => setNewRegion(e.target.value)}
                  className="w-full px-3 py-2 rounded-lg border border-stone-300 bg-white"
                />
              </div>
              <div>
                <label className="font-semibold text-stone-700 block mb-1">Điểm SCA</label>
                <input
                  type="number"
                  step="0.1"
                  value={newSca}
                  onChange={(e) => setNewSca(e.target.value)}
                  className="w-full px-3 py-2 rounded-lg border border-stone-300 bg-white"
                />
              </div>
              <div>
                <label className="font-semibold text-stone-700 block mb-1">Giá bán 250g (VNĐ)</label>
                <input
                  type="number"
                  value={newPrice}
                  onChange={(e) => setNewPrice(e.target.value)}
                  className="w-full px-3 py-2 rounded-lg border border-stone-300 bg-white"
                />
              </div>
              <div>
                <label className="font-semibold text-stone-700 block mb-1">Số lượng nhập kho</label>
                <input
                  type="number"
                  min={0}
                  value={newStock}
                  onChange={(e) => setNewStock(e.target.value)}
                  className="w-full px-3 py-2 rounded-lg border border-stone-300 bg-white"
                />
              </div>
              <div>
                <label className="font-semibold text-stone-700 block mb-1">Giống hạt (Varietal)</label>
                <input
                  type="text"
                  value={newVarietal}
                  onChange={(e) => setNewVarietal(e.target.value)}
                  placeholder="VD: Geisha, Bourbon..."
                  className="w-full px-3 py-2 rounded-lg border border-stone-300 bg-white"
                />
              </div>
              <div>
                <label className="font-semibold text-stone-700 block mb-1">Độ cao (MASL)</label>
                <input
                  type="text"
                  value={newAltitude}
                  onChange={(e) => setNewAltitude(e.target.value)}
                  placeholder="VD: 1.750 - 1.900m"
                  className="w-full px-3 py-2 rounded-lg border border-stone-300 bg-white"
                />
              </div>
              <div>
                <label className="font-semibold text-stone-700 block mb-1">Hương vị (cách bởi dấu phẩy)</label>
                <input
                  type="text"
                  value={newNotes}
                  onChange={(e) => setNewNotes(e.target.value)}
                  placeholder="Hoa nhài, Cam Bergamot, Mật ong"
                  className="w-full px-3 py-2 rounded-lg border border-stone-300 bg-white"
                />
              </div>
              <div>
                <label className="font-semibold text-stone-700 block mb-1">Mức rang (Roast Level)</label>
                <CustomDropdown
                  value={newRoast}
                  options={ROAST_LEVEL_OPTIONS}
                  onChange={setNewRoast}
                  buttonClassName="w-full px-3 py-2 rounded-lg border border-stone-300 bg-white text-xs"
                />
              </div>
              <div>
                <label className="font-semibold text-stone-700 block mb-1">Phương pháp sơ chế</label>
                <CustomDropdown
                  value={newProcess}
                  options={PROCESS_METHOD_OPTIONS}
                  onChange={setNewProcess}
                  buttonClassName="w-full px-3 py-2 rounded-lg border border-stone-300 bg-white text-xs"
                />
              </div>
              <div>
                <label className="font-semibold text-stone-700 block mb-1">Mã SKU (tuỳ chọn)</label>
                <input
                  type="text"
                  value={newProductSkuCode}
                  onChange={(e) => setNewProductSkuCode(e.target.value.toUpperCase())}
                  placeholder="Tự sinh nếu để trống"
                  className="w-full px-3 py-2 rounded-lg border border-stone-300 bg-white font-mono uppercase"
                />
              </div>
              <div>
                <label className="font-semibold text-stone-700 block mb-1">Danh mục mặt hàng</label>
                <CustomDropdown
                  value={newCategory}
                  options={PRODUCT_CATEGORY_OPTIONS}
                  onChange={setNewCategory}
                  buttonClassName="w-full px-3 py-2 rounded-lg border border-stone-300 bg-white text-xs"
                />
              </div>
              <div>
                <label className="font-semibold text-stone-700 block mb-1">Đối tác / Nhà cung cấp</label>
                <input
                  type="text"
                  value={newSupplier}
                  onChange={(e) => setNewSupplier(e.target.value)}
                  placeholder="VD: Finca La Minita / Đối tác VN"
                  className="w-full px-3 py-2 rounded-lg border border-stone-300 bg-white"
                />
              </div>
            </div>

            <div>
              <label className="font-semibold text-stone-700 block mb-1">Mô tả ngắn</label>
              <textarea
                rows={2}
                value={newDesc}
                onChange={(e) => setNewDesc(e.target.value)}
                placeholder="Mô tả mẻ rang, câu chuyện nông trại..."
                className="w-full px-3 py-2 rounded-lg border border-stone-300 bg-white"
              />
            </div>

            <div className="grid grid-cols-1 sm:grid-cols-2 gap-3 items-center pt-1">
              <div>
                <label className="font-semibold text-stone-700 block mb-1">
                  Tải ảnh sản phẩm từ máy tính (JPG/PNG/WEBP, tối đa 5MB)
                </label>
                <label className="inline-flex items-center gap-2 px-3.5 py-2 rounded-xl border border-stone-300 bg-white hover:bg-stone-100 cursor-pointer font-semibold text-stone-700">
                  <ImagePlus className="w-4 h-4 text-amber-800" />
                  <span>{isUploadingNewImg ? 'Đang tải ảnh lên...' : 'Chọn tệp ảnh từ máy'}</span>
                  <input
                    type="file"
                    accept="image/png,image/jpeg,image/webp,image/gif"
                    className="hidden"
                    disabled={isUploadingNewImg}
                    onChange={(e) => void handleImageUpload(e.target.files?.[0], 'NEW')}
                  />
                </label>
              </div>
              <div>
                <label className="font-semibold text-stone-700 block mb-1">
                  Hoặc URL ảnh sau khi upload
                </label>
                <div className="flex items-center gap-2">
                  <input
                    type="text"
                    value={newThumbnailUrl}
                    onChange={(e) => setNewThumbnailUrl(e.target.value)}
                    placeholder="/api/v1/products/images/..."
                    className="w-full px-3 py-2 rounded-lg border border-stone-300 bg-white font-mono text-[11px]"
                  />
                  {newThumbnailUrl && (
                    <img
                      src={newThumbnailUrl}
                      alt="Preview"
                      className="w-10 h-10 rounded-lg object-cover border border-stone-200 shrink-0"
                    />
                  )}
                </div>
              </div>
            </div>

            <div className="flex items-center justify-end gap-2">
              <button
                type="button"
                onClick={() => setShowAddModal(false)}
                className="px-4 py-2 rounded-lg bg-stone-200 text-stone-700 font-semibold"
              >
                Đóng
              </button>
              <button
                type="submit"
                className="px-4 py-2 rounded-lg bg-amber-800 text-white font-bold"
              >
                Lưu sản phẩm
              </button>
            </div>
          </form>
        )}

        <div className="overflow-x-auto">
          <table className="w-full text-left text-xs">
            <thead>
              <tr className="border-b border-stone-200 text-stone-500 uppercase">
                <th className="py-3 font-semibold">Sản phẩm &amp; Biến thể SKU</th>
                <th className="py-3 font-semibold">Xuất xứ &amp; SCA</th>
                <th className="py-3 font-semibold">Giá bán 250g (VNĐ)</th>
                <th className="py-3 font-semibold">Tồn kho &amp; @Version</th>
                <th className="py-3 font-semibold">Trạng thái</th>
                <th className="py-3 font-semibold text-right">Thao tác</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-stone-100">
              {isLoading ? (
                <tr>
                  <td colSpan={6} className="py-12 text-center text-stone-400">
                    Đang tải danh sách sản phẩm từ product-service...
                  </td>
                </tr>
              ) : pagedProducts.length === 0 ? (
                <tr>
                  <td colSpan={6} className="py-12 text-center text-stone-400">
                    Không có sản phẩm nào phù hợp bộ lọc hiện tại.
                  </td>
                </tr>
              ) : (
                pagedProducts.map((product) => {
                  const sku = product.skus[0];
                  const isLow = sku.availableStock < 30;
                  return (
                    <tr key={product.id} className="hover:bg-stone-50">
                      <td className="py-4">
                        <div className="flex items-center gap-3">
                          <img
                            src={product.thumbnailUrl}
                            alt={product.name}
                            className="w-10 h-10 rounded-lg object-cover border border-stone-200"
                          />
                          <div>
                            <div className="font-bold text-stone-900">{product.name}</div>
                            <div className="flex flex-wrap items-center gap-1.5 mt-0.5">
                              <span className="font-mono text-[11px] text-stone-500">{sku.skuCode}</span>
                              <span className="px-1.5 py-0.5 rounded bg-amber-50 text-amber-800 border border-amber-200 text-[10px] font-bold">
                                {product.skus.length} SKU
                              </span>
                              {product.category && (
                                <span className="px-1.5 py-0.5 rounded bg-stone-100 text-stone-600 text-[10px] font-semibold">
                                  {product.category}
                                </span>
                              )}
                              {product.supplierName && (
                                <span className="text-[10px] text-stone-400 truncate max-w-[140px]">
                                  • {product.supplierName}
                                </span>
                              )}
                            </div>
                          </div>
                        </div>
                      </td>
                      <td className="py-4 text-stone-700">
                        {product.coffeeMetadata.originCountry} •{' '}
                        <strong className="text-amber-800">
                          SCA {product.coffeeMetadata.cuppingScore}
                        </strong>
                      </td>
                      <td className="py-4">
                        <input
                          type="number"
                          key={`${product.id}-${sku.basePriceVnd}`}
                          step={10000}
                          min={1000}
                          defaultValue={sku.basePriceVnd}
                          onBlur={async (e) => {
                            const nextVal = Number(e.target.value);
                            if (Number.isNaN(nextVal) || nextVal < 1000 || nextVal === sku.basePriceVnd) return;
                            await updateProductPriceAndStatus(
                              product.id,
                              nextVal,
                              product.active
                            );
                            setReloadTick((t) => t + 1);
                          }}
                          className="w-28 px-2.5 py-1.5 rounded-lg border border-stone-300 font-bold text-stone-900"
                        />
                      </td>
                      <td className="py-4">
                        <div className="flex items-center gap-2">
                          <span className="font-bold text-stone-900">{sku.availableStock} túi</span>
                          <span className="px-1.5 py-0.5 rounded bg-stone-100 text-stone-500 font-mono text-[10px]">
                            v{sku.version}
                          </span>
                          {isLow && (
                            <span className="px-2 py-0.5 rounded-full bg-rose-50 text-rose-700 border border-rose-200 text-[10px] font-bold">
                              Sắp hết
                            </span>
                          )}
                        </div>
                      </td>
                      <td className="py-4">
                        <button
                          type="button"
                          onClick={() => void handleDiscontinue(product)}
                          className={`px-2.5 py-1 rounded-full text-[11px] font-bold border ${
                            product.active
                              ? 'bg-emerald-50 text-emerald-700 border-emerald-200'
                              : 'bg-stone-100 text-stone-500 border-stone-200'
                          }`}
                        >
                          {product.active ? 'Đang bán' : 'Ngừng kinh doanh'}
                        </button>
                      </td>
                      <td className="py-4 text-right">
                        <div className="inline-flex items-center gap-2">
                          <button
                            type="button"
                            onClick={() => openEditDrawer(product)}
                            className="inline-flex items-center gap-1 px-3 py-1.5 rounded-lg bg-stone-100 hover:bg-stone-200 text-stone-700 font-bold transition"
                          >
                            <Edit3 className="w-3.5 h-3.5" />
                            <span>Sửa &amp; SKU</span>
                          </button>

                          <button
                            type="button"
                            onClick={async () => {
                              await updateProductStock(product.id, sku.availableStock + 10);
                              setReloadTick((t) => t + 1);
                            }}
                            className="inline-flex items-center gap-1 px-3 py-1.5 rounded-lg bg-stone-900 hover:bg-amber-800 text-white font-bold transition"
                          >
                            <Plus className="w-3.5 h-3.5" />
                            <span>+10 túi</span>
                          </button>

                          {product.active && (
                            <button
                              type="button"
                              onClick={() => void handleDiscontinue(product)}
                              title="Ngừng kinh doanh sản phẩm"
                              className="inline-flex items-center gap-1 px-2.5 py-1.5 rounded-lg bg-rose-50 hover:bg-rose-100 text-rose-700 border border-rose-200 font-bold transition"
                            >
                              <Archive className="w-3.5 h-3.5" />
                            </button>
                          )}
                        </div>
                      </td>
                    </tr>
                  );
                })
              )}
            </tbody>
          </table>
        </div>

        <PaginationBar
          page={page}
          size={pageSize}
          totalElements={totalElements}
          onPageChange={setPage}
          onSizeChange={(s) => {
            setPageSize(s);
            setPage(0);
          }}
        />
      </div>

      {/* =====================================================================
          SLIDE-OVER EDIT PRODUCT & MULTI-SKU DRAWER
      ===================================================================== */}
      {editingProduct && (
        <div className="fixed inset-0 z-50 flex justify-end">
          <div
            onClick={() => setEditingProduct(null)}
            className="fixed inset-0 bg-stone-900/40 backdrop-blur-sm"
          />

          <form
            onSubmit={handleSaveEditDrawer}
            className="relative z-10 w-full max-w-2xl bg-white h-full shadow-2xl flex flex-col justify-between text-xs"
          >
            <div className="px-6 py-4 border-b border-stone-200 flex items-center justify-between">
              <div>
                <h3 className="text-base font-black text-stone-900">
                  Chỉnh sửa Sản phẩm &amp; Biến thể SKU
                </h3>
                <span className="font-mono text-[11px] text-stone-500">
                  {editingProduct.skus.length} biến thể • JPA @Version: v{editingProduct.skus[0].version}
                </span>
              </div>
              <button
                type="button"
                onClick={() => setEditingProduct(null)}
                className="p-1.5 rounded-lg text-stone-400 hover:text-stone-800 hover:bg-stone-100"
              >
                <X className="w-5 h-5" />
              </button>
            </div>

            <div className="flex-1 overflow-y-auto p-6 space-y-5">
              {/* Thumbnail Upload Preview */}
              <div className="p-4 rounded-2xl bg-stone-50 border border-stone-200 flex flex-wrap items-center gap-4">
                <img
                  src={editThumbnailUrl || editingProduct.thumbnailUrl}
                  alt={editName}
                  className="w-16 h-16 rounded-xl object-cover border border-stone-200 bg-white"
                />
                <div className="flex-1 min-w-[200px] space-y-2">
                  <div className="flex flex-wrap items-center gap-2">
                    <label className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-lg bg-white border border-stone-300 hover:bg-stone-100 cursor-pointer font-bold text-stone-700">
                      <ImagePlus className="w-3.5 h-3.5 text-amber-800" />
                      <span>{isUploadingEditImg ? 'Đang tải...' : 'Tải ảnh mới lên server'}</span>
                      <input
                        type="file"
                        accept="image/png,image/jpeg,image/webp,image/gif"
                        className="hidden"
                        disabled={isUploadingEditImg}
                        onChange={(e) => void handleImageUpload(e.target.files?.[0], 'EDIT')}
                      />
                    </label>
                  </div>
                  <input
                    type="text"
                    value={editThumbnailUrl}
                    onChange={(e) => setEditThumbnailUrl(e.target.value)}
                    placeholder="URL ảnh đại diện"
                    className="w-full px-3 py-1.5 rounded-lg border border-stone-300 bg-white font-mono text-[11px]"
                  />
                </div>
              </div>

              <div>
                <label className="font-bold text-stone-700 block mb-1">Tên sản phẩm</label>
                <input
                  type="text"
                  required
                  value={editName}
                  onChange={(e) => setEditName(e.target.value)}
                  className="w-full px-3.5 py-2.5 rounded-xl border border-stone-300 text-stone-900 font-semibold"
                />
              </div>

              <div className="grid grid-cols-2 gap-3">
                <div>
                  <label className="font-bold text-stone-700 block mb-1">Quốc gia</label>
                  <input
                    type="text"
                    value={editOrigin}
                    onChange={(e) => setEditOrigin(e.target.value)}
                    className="w-full px-3.5 py-2.5 rounded-xl border border-stone-300"
                  />
                </div>
                <div>
                  <label className="font-bold text-stone-700 block mb-1">Vùng trồng</label>
                  <input
                    type="text"
                    value={editRegion}
                    onChange={(e) => setEditRegion(e.target.value)}
                    className="w-full px-3.5 py-2.5 rounded-xl border border-stone-300"
                  />
                </div>
              </div>

              <div className="grid grid-cols-2 gap-3">
                <div>
                  <label className="font-bold text-stone-700 block mb-1">Danh mục mặt hàng</label>
                  <CustomDropdown
                    value={editCategory}
                    options={PRODUCT_CATEGORY_OPTIONS}
                    onChange={setEditCategory}
                    align="left"
                    buttonClassName="h-10 px-3 rounded-xl text-xs font-semibold"
                  />
                </div>
                <div>
                  <label className="font-bold text-stone-700 block mb-1">Đối tác / Nhà cung cấp</label>
                  <input
                    type="text"
                    value={editSupplier}
                    onChange={(e) => setEditSupplier(e.target.value)}
                    className="w-full px-3.5 py-2.5 rounded-xl border border-stone-300"
                  />
                </div>
              </div>

              <div className="grid grid-cols-2 gap-3">
                <div>
                  <label className="font-bold text-stone-700 block mb-1">Mức độ rang (Roast Level)</label>
                  <CustomDropdown
                    value={editRoast}
                    options={ROAST_LEVEL_OPTIONS}
                    onChange={(val) => setEditRoast(val)}
                    align="left"
                    buttonClassName="h-10 px-3 rounded-xl text-xs font-semibold"
                  />
                </div>
                <div>
                  <label className="font-bold text-stone-700 block mb-1">Phương pháp sơ chế</label>
                  <CustomDropdown
                    value={editProcess}
                    options={PROCESS_METHOD_OPTIONS}
                    onChange={(val) => setEditProcess(val)}
                    align="right"
                    buttonClassName="h-10 px-3 rounded-xl text-xs font-semibold"
                  />
                </div>
              </div>

              <div className="grid grid-cols-3 gap-3">
                <div>
                  <label className="font-bold text-stone-700 block mb-1">Điểm SCA</label>
                  <input
                    type="number"
                    step="0.1"
                    value={editSca}
                    onChange={(e) => setEditSca(e.target.value)}
                    className="w-full px-3.5 py-2.5 rounded-xl border border-stone-300 font-bold text-amber-800"
                  />
                </div>
                <div>
                  <label className="font-bold text-stone-700 block mb-1">Giá mặc định (VNĐ)</label>
                  <input
                    type="number"
                    step={10000}
                    value={editPrice}
                    onChange={(e) => setEditPrice(e.target.value)}
                    className="w-full px-3.5 py-2.5 rounded-xl border border-stone-300 font-bold"
                  />
                </div>
                <div>
                  <label className="font-bold text-stone-700 block mb-1">Tồn kho mặc định</label>
                  <input
                    type="number"
                    min={0}
                    value={editStock}
                    onChange={(e) => setEditStock(e.target.value)}
                    className="w-full px-3.5 py-2.5 rounded-xl border border-stone-300 font-bold"
                  />
                </div>
              </div>

              <div>
                <label className="font-bold text-stone-700 block mb-1">Mô tả ngắn</label>
                <textarea
                  rows={2}
                  value={editDesc}
                  onChange={(e) => setEditDesc(e.target.value)}
                  className="w-full px-3.5 py-2.5 rounded-xl border border-stone-300"
                />
              </div>

              {/* Multi-SKU Variants Management */}
              <div className="pt-2 border-t border-stone-200 space-y-3">
                <div className="flex items-center gap-2 font-bold text-stone-900">
                  <Layers className="w-4 h-4 text-amber-800" />
                  <span>Danh sách biến thể SKU (250g / 500g / 1kg &amp; Cỡ xay)</span>
                </div>

                <div className="space-y-2">
                  {editingProduct.skus.map((sku) => (
                    <div
                      key={sku.id}
                      className="p-3 rounded-xl bg-stone-50 border border-stone-200 flex flex-wrap items-center justify-between gap-2"
                    >
                      <div>
                        <div className="font-mono font-bold text-stone-900">{sku.skuCode}</div>
                        <div className="text-[11px] text-stone-500">
                          {sku.weightGrams}g • {sku.grindOption} • Giá: {formatVnd(sku.basePriceVnd)} • Tồn: {sku.availableStock}
                        </div>
                      </div>
                      <div className="flex flex-wrap items-center gap-1.5">
                        <input
                          type="number"
                          key={`${sku.id}-price-${sku.basePriceVnd}`}
                          defaultValue={sku.basePriceVnd}
                          min={1000}
                          step={5000}
                          title="Giá bán SKU (VNĐ) - rời ô để lưu"
                          onBlur={(e) => {
                            const val = Number(e.target.value);
                            if (!Number.isNaN(val) && val >= 1000 && val !== sku.basePriceVnd) {
                              void handleUpdateSkuVariant(sku.id, val, sku.availableStock);
                            }
                          }}
                          className="w-24 px-2 py-1 rounded-lg border border-stone-300 bg-white text-[11px] font-bold text-stone-900"
                        />
                        <input
                          type="number"
                          key={`${sku.id}-stock-${sku.availableStock}`}
                          defaultValue={sku.availableStock}
                          min={0}
                          title="Tồn kho SKU - rời ô để lưu"
                          onBlur={(e) => {
                            const val = Number(e.target.value);
                            if (!Number.isNaN(val) && val >= 0 && val !== sku.availableStock) {
                              void handleUpdateSkuVariant(sku.id, sku.basePriceVnd, val);
                            }
                          }}
                          className="w-16 px-2 py-1 rounded-lg border border-stone-300 bg-white text-[11px] font-bold text-stone-900"
                        />
                        <button
                          type="button"
                          disabled={skuBusyId === sku.id}
                          onClick={() =>
                            void handleUpdateSkuVariant(
                              sku.id,
                              sku.basePriceVnd,
                              sku.availableStock + 5
                            )
                          }
                          className="px-2.5 py-1 rounded-lg bg-stone-900 hover:bg-amber-800 text-white font-bold"
                        >
                          +5 tồn
                        </button>
                        {editingProduct.skus.length > 1 && (
                          <button
                            type="button"
                            disabled={skuBusyId === sku.id}
                            onClick={() => void handleDeleteSkuVariant(sku.id)}
                            className="p-1.5 rounded-lg bg-rose-50 hover:bg-rose-100 text-rose-700 border border-rose-200"
                            title="Xóa biến thể SKU"
                          >
                            <Trash2 className="w-3.5 h-3.5" />
                          </button>
                        )}
                      </div>
                    </div>
                  ))}
                </div>

                <div className="p-3.5 rounded-xl bg-amber-50/60 border border-amber-200 space-y-2.5">
                  <div className="font-bold text-amber-950">Thêm biến thể SKU mới</div>
                  <div className="grid grid-cols-2 sm:grid-cols-5 gap-2">
                    <input
                      type="text"
                      placeholder="Mã SKU *"
                      value={newSkuCode}
                      onChange={(e) => setNewSkuCode(e.target.value)}
                      className="col-span-2 sm:col-span-2 px-2.5 py-1.5 rounded-lg border border-stone-300 bg-white font-mono"
                    />
                    <input
                      type="number"
                      placeholder="Gram (500)"
                      value={newSkuWeight}
                      onChange={(e) => setNewSkuWeight(e.target.value)}
                      className="px-2.5 py-1.5 rounded-lg border border-stone-300 bg-white"
                    />
                    <input
                      type="number"
                      placeholder="Giá VNĐ"
                      value={newSkuPrice}
                      onChange={(e) => setNewSkuPrice(e.target.value)}
                      className="px-2.5 py-1.5 rounded-lg border border-stone-300 bg-white"
                    />
                    <input
                      type="number"
                      placeholder="Tồn kho"
                      value={newSkuStock}
                      onChange={(e) => setNewSkuStock(e.target.value)}
                      className="px-2.5 py-1.5 rounded-lg border border-stone-300 bg-white"
                    />
                  </div>
                  <div className="flex flex-wrap items-center justify-between gap-2">
                    <CustomDropdown
                      value={newSkuGrind}
                      options={GRIND_OPTIONS}
                      onChange={(val) => setNewSkuGrind(val)}
                      align="left"
                      className="w-52"
                      buttonClassName="h-8 px-3 rounded-lg text-xs font-semibold bg-white"
                    />
                    <button
                      type="button"
                      disabled={skuBusyId === 'ADD'}
                      onClick={() => void handleAddSkuVariant()}
                      className="inline-flex items-center gap-1 px-3 py-1.5 rounded-lg bg-amber-800 hover:bg-amber-900 text-white font-bold"
                    >
                      <Plus className="w-3.5 h-3.5" />
                      <span>{skuBusyId === 'ADD' ? 'Đang thêm...' : 'Thêm SKU'}</span>
                    </button>
                  </div>
                </div>
              </div>
            </div>

            <div className="px-6 py-4 border-t border-stone-200 bg-stone-50 flex items-center justify-end gap-2.5">
              <button
                type="button"
                onClick={() => setEditingProduct(null)}
                className="px-4 py-2.5 rounded-xl bg-stone-200 hover:bg-stone-300 text-stone-800 font-bold"
              >
                Hủy bỏ
              </button>
              <button
                type="submit"
                className="inline-flex items-center gap-1.5 px-5 py-2.5 rounded-xl bg-amber-800 hover:bg-amber-900 text-white font-bold shadow-sm"
              >
                <Save className="w-4 h-4" />
                <span>Lưu &amp; Tăng @Version</span>
              </button>
            </div>
          </form>
        </div>
      )}
    </>
  );
};
